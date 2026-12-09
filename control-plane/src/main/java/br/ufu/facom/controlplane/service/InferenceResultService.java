package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.ExecutionStatus;
import br.ufu.facom.controlplane.domain.InferenceJob;
import br.ufu.facom.controlplane.domain.ModelPrediction;
import br.ufu.facom.controlplane.domain.ModelRegistry;
import br.ufu.facom.controlplane.messaging.InferenceCompletedEvent;
import br.ufu.facom.controlplane.messaging.InferenceFailedEvent;
import br.ufu.facom.controlplane.repository.CommentRepository;
import br.ufu.facom.controlplane.repository.InferenceJobRepository;
import br.ufu.facom.controlplane.repository.ModelPredictionRepository;
import br.ufu.facom.controlplane.repository.ModelRegistryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InferenceResultService {

    private static final Logger log = LoggerFactory.getLogger(InferenceResultService.class);

    private final CommentRepository commentRepository;
    private final ModelRegistryRepository modelRegistryRepository;
    private final ModelPredictionRepository predictionRepository;
    private final InferenceJobRepository jobRepository;

    public InferenceResultService(
            CommentRepository commentRepository,
            ModelRegistryRepository modelRegistryRepository,
            ModelPredictionRepository predictionRepository,
            InferenceJobRepository jobRepository
    ) {
        this.commentRepository = commentRepository;
        this.modelRegistryRepository = modelRegistryRepository;
        this.predictionRepository = predictionRepository;
        this.jobRepository = jobRepository;
    }

    @Transactional
    public void handleCompleted(InferenceCompletedEvent event) {
        if (event.commentId() == null || event.modelKey() == null || event.pipelineVersion() == null || event.predictedLabel() == null) {
            log.warn("Ignoring incomplete inference.completed event: {}", event);
            return;
        }

        Comment comment = commentRepository.findById(event.commentId()).orElse(null);
        ModelRegistry model = modelRegistryRepository.findByModelKey(event.modelKey()).orElse(null);
        if (comment == null || model == null) {
            log.warn("Ignoring inference.completed for unknown commentId={} or modelKey={}",
                    event.commentId(), event.modelKey());
            return;
        }

        boolean alreadyExists = predictionRepository
                .findByCommentIdAndModelIdAndPipelineVersion(comment.getId(), model.getId(), event.pipelineVersion())
                .isPresent();
        if (alreadyExists) {
            log.info("Skipping duplicate inference.completed for commentId={}, modelKey={}, version={}",
                    comment.getId(), model.getModelKey(), event.pipelineVersion());
            return;
        }

        InferenceJob job = event.jobId() != null
                ? jobRepository.findByIdForUpdate(event.jobId()).orElse(null)
                : null;

        ModelPrediction prediction = ModelPrediction.success(
                comment,
                model,
                job,
                event.pipelineVersion(),
                event.predictedLabel(),
                event.confidenceScore(),
                event.reasoning(),
                event.featureAttributions(),
                Math.max(0, event.latencyMs())
        );

        predictionRepository.save(prediction);
        comment.markEvaluated();
        commentRepository.save(comment);

        if (job != null) {
            job.recordSuccess();
            jobRepository.save(job);
        }
    }

    @Transactional
    public void handleFailed(InferenceFailedEvent event) {
        if (event.commentId() == null || event.modelKey() == null || event.pipelineVersion() == null) {
            log.warn("Ignoring incomplete inference.failed event: {}", event);
            return;
        }

        Comment comment = commentRepository.findById(event.commentId()).orElse(null);
        ModelRegistry model = modelRegistryRepository.findByModelKey(event.modelKey()).orElse(null);
        if (comment == null || model == null) {
            log.warn("Ignoring inference.failed for unknown commentId={} or modelKey={}",
                    event.commentId(), event.modelKey());
            return;
        }

        boolean alreadyExists = predictionRepository
                .findByCommentIdAndModelIdAndPipelineVersion(comment.getId(), model.getId(), event.pipelineVersion())
                .isPresent();
        if (alreadyExists) {
            log.info("Skipping duplicate inference.failed for commentId={}, modelKey={}, version={}",
                    comment.getId(), model.getModelKey(), event.pipelineVersion());
            return;
        }

        InferenceJob job = event.jobId() != null
                ? jobRepository.findByIdForUpdate(event.jobId()).orElse(null)
                : null;

        ExecutionStatus failureStatus = (event.executionStatus() == ExecutionStatus.TIMEOUT)
                ? ExecutionStatus.TIMEOUT
                : ExecutionStatus.ERROR;

        ModelPrediction prediction = ModelPrediction.failure(
                comment,
                model,
                job,
                event.pipelineVersion(),
                failureStatus,
                Math.max(0, event.latencyMs()),
                event.errorCode(),
                event.errorMessage()
        );

        predictionRepository.save(prediction);

        if (job != null) {
            job.recordFailure();
            jobRepository.save(job);
        }
    }
}