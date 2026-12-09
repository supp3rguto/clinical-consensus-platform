package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.CommentStatus;
import br.ufu.facom.controlplane.domain.InferenceJob;
import br.ufu.facom.controlplane.domain.ModelRegistry;
import br.ufu.facom.controlplane.dto.CreateInferenceJobRequest;
import br.ufu.facom.controlplane.dto.InferenceJobResponse;
import br.ufu.facom.controlplane.exception.ResourceNotFoundException;
import br.ufu.facom.controlplane.messaging.InferenceEventProducer;
import br.ufu.facom.controlplane.messaging.InferenceRequestedEvent;
import br.ufu.facom.controlplane.repository.CommentRepository;
import br.ufu.facom.controlplane.repository.InferenceJobRepository;
import br.ufu.facom.controlplane.repository.ModelPredictionRepository;
import br.ufu.facom.controlplane.repository.ModelRegistryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InferenceJobService {

    private final CommentRepository commentRepository;
    private final ModelRegistryRepository modelRegistryRepository;
    private final ModelPredictionRepository predictionRepository;
    private final InferenceJobRepository jobRepository;
    private final InferenceEventProducer eventProducer;
    private final TransactionTemplate transactionTemplate;

    public InferenceJobService(
            CommentRepository commentRepository,
            ModelRegistryRepository modelRegistryRepository,
            ModelPredictionRepository predictionRepository,
            InferenceJobRepository jobRepository,
            InferenceEventProducer eventProducer,
            TransactionTemplate transactionTemplate
    ) {
        this.commentRepository = commentRepository;
        this.modelRegistryRepository = modelRegistryRepository;
        this.predictionRepository = predictionRepository;
        this.jobRepository = jobRepository;
        this.eventProducer = eventProducer;
        this.transactionTemplate = transactionTemplate;
    }

    public InferenceJobResponse createAndDispatch(CreateInferenceJobRequest request) {
        DispatchPlan plan = transactionTemplate.execute(status -> prepareAndPersistJob(request));
        if (plan == null) {
            throw new IllegalStateException("Failed to initialize inference job");
        }

        for (InferenceRequestedEvent event : plan.events()) {
            eventProducer.publishRequest(event);
        }

        return plan.response();
    }

    @Transactional(readOnly = true)
    public InferenceJobResponse getJob(UUID jobId) {
        InferenceJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Inference job not found: " + jobId));
        return InferenceJobResponse.from(job);
    }

    @Transactional(readOnly = true)
    public List<InferenceJobResponse> listJobs() {
        return jobRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(InferenceJobResponse::from)
                .toList();
    }

    private DispatchPlan prepareAndPersistJob(CreateInferenceJobRequest request) {
        String pipelineVersion = request.pipelineVersion().trim();
        List<ModelRegistry> models = resolveActiveModels(request.modelKeys());
        List<Comment> comments = resolveTargetComments(request.commentIds());

        UUID jobId = UUID.randomUUID();
        Instant now = Instant.now();
        List<InferenceRequestedEvent> events = new ArrayList<>();
        int totalExpected = 0;

        for (Comment comment : comments) {
            List<String> pendingModelKeys = new ArrayList<>();
            for (ModelRegistry model : models) {
                boolean alreadyRecorded = predictionRepository
                        .findByCommentIdAndModelIdAndPipelineVersion(comment.getId(), model.getId(), pipelineVersion)
                        .isPresent();
                if (!alreadyRecorded) {
                    pendingModelKeys.add(model.getModelKey());
                }
            }

            if (!pendingModelKeys.isEmpty()) {
                totalExpected += pendingModelKeys.size();
                events.add(new InferenceRequestedEvent(
                        jobId,
                        comment.getId(),
                        comment.getExternalCommentId(),
                        comment.getTextContent(),
                        pipelineVersion,
                        pendingModelKeys,
                        now
                ));
            }
        }

        if (totalExpected == 0) {
            throw new IllegalArgumentException(
                    "All requested (comment, model) predictions already exist for pipelineVersion: " + pipelineVersion
            );
        }

        List<String> targetModelKeys = models.stream().map(ModelRegistry::getModelKey).toList();
        InferenceJob savedJob = jobRepository.save(new InferenceJob(
                jobId,
                targetModelKeys,
                pipelineVersion,
                totalExpected
        ));

        return new DispatchPlan(InferenceJobResponse.from(savedJob), events);
    }

    private List<ModelRegistry> resolveActiveModels(List<String> requestedKeys) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String key : requestedKeys) {
            if (key != null && !key.isBlank()) {
                normalized.add(key.trim());
            }
        }
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("At least one non-blank modelKey is required");
        }

        Map<String, ModelRegistry> found = modelRegistryRepository.findByModelKeyInAndActiveTrue(normalized)
                .stream()
                .collect(Collectors.toMap(ModelRegistry::getModelKey, Function.identity()));

        List<String> missing = normalized.stream()
                .filter(k -> !found.containsKey(k))
                .toList();
        if (!missing.isEmpty()) {
            throw new ResourceNotFoundException("Active registered models not found: " + String.join(", ", missing));
        }

        return normalized.stream().map(found::get).toList();
    }

    private List<Comment> resolveTargetComments(List<Long> commentIds) {
        if (commentIds == null || commentIds.isEmpty()) {
            List<Comment> pending = commentRepository.findByStatus(CommentStatus.PENDING_INFERENCE);
            if (pending.isEmpty()) {
                throw new IllegalArgumentException("No comments in PENDING_INFERENCE state available to dispatch");
            }
            return pending;
        }

        Set<Long> uniqueIds = new LinkedHashSet<>(commentIds);
        List<Comment> found = commentRepository.findAllById(uniqueIds);
        Set<Long> foundIds = found.stream().map(Comment::getId).collect(Collectors.toSet());
        List<Long> missing = uniqueIds.stream().filter(id -> !foundIds.contains(id)).toList();
        if (!missing.isEmpty()) {
            throw new ResourceNotFoundException("Comments not found: " + missing);
        }
        return found;
    }

    private record DispatchPlan(
            InferenceJobResponse response,
            List<InferenceRequestedEvent> events
    ) {
    }
}