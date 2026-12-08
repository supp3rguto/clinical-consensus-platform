package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.ExecutionStatus;
import br.ufu.facom.controlplane.domain.ModelPrediction;
import br.ufu.facom.controlplane.domain.ModelRegistry;
import br.ufu.facom.controlplane.domain.Video;
import br.ufu.facom.controlplane.dto.DatasetImportRequest;
import br.ufu.facom.controlplane.dto.DatasetImportResponse;
import br.ufu.facom.controlplane.exception.ResourceNotFoundException;
import br.ufu.facom.controlplane.repository.CommentRepository;
import br.ufu.facom.controlplane.repository.ModelPredictionRepository;
import br.ufu.facom.controlplane.repository.ModelRegistryRepository;
import br.ufu.facom.controlplane.repository.VideoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DatasetIngestionService {

    private final VideoRepository videoRepository;
    private final CommentRepository commentRepository;
    private final ModelRegistryRepository modelRegistryRepository;
    private final ModelPredictionRepository predictionRepository;

    public DatasetIngestionService(
            VideoRepository videoRepository,
            CommentRepository commentRepository,
            ModelRegistryRepository modelRegistryRepository,
            ModelPredictionRepository predictionRepository
    ) {
        this.videoRepository = videoRepository;
        this.commentRepository = commentRepository;
        this.modelRegistryRepository = modelRegistryRepository;
        this.predictionRepository = predictionRepository;
    }

    @Transactional
    public DatasetImportResponse importDataset(DatasetImportRequest request) {
        int videosCreated = 0;
        int commentsCreated = 0;
        int predictionsCreated = 0;
        int predictionsSkipped = 0;
        Map<String, Long> commentIdByExternalId = new LinkedHashMap<>();

        for (DatasetImportRequest.VideoImportItem videoItem : request.videos()) {
            Video video = videoRepository.findByExternalVideoId(videoItem.externalVideoId()).orElse(null);
            if (video == null) {
                video = videoRepository.save(new Video(
                        videoItem.externalVideoId(),
                        videoItem.title(),
                        videoItem.channelName(),
                        videoItem.searchQuery(),
                        videoItem.viewCountAtCapture(),
                        videoItem.selectionCriteria()
                ));
                videosCreated++;
            }

            for (DatasetImportRequest.CommentImportItem commentItem : videoItem.comments()) {
                Comment comment = commentRepository.findByExternalCommentId(commentItem.externalCommentId()).orElse(null);
                if (comment == null) {
                    comment = commentRepository.save(new Comment(
                            commentItem.externalCommentId(),
                            video,
                            commentItem.textContent()
                    ));
                    commentsCreated++;
                }
                commentIdByExternalId.put(comment.getExternalCommentId(), comment.getId());

                List<DatasetImportRequest.PredictionImportItem> predictions = commentItem.predictions();
                if (predictions == null || predictions.isEmpty()) {
                    continue;
                }

                boolean hasAnyPrediction = false;
                for (DatasetImportRequest.PredictionImportItem predItem : predictions) {
                    ModelRegistry model = modelRegistryRepository.findByModelKey(predItem.modelKey())
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "Registered model not found: " + predItem.modelKey()
                            ));

                    boolean exists = predictionRepository
                            .findByCommentIdAndModelIdAndPipelineVersion(
                                    comment.getId(),
                                    model.getId(),
                                    predItem.pipelineVersion()
                            )
                            .isPresent();

                    if (exists) {
                        predictionsSkipped++;
                        hasAnyPrediction = true;
                        continue;
                    }

                    ModelPrediction prediction = buildPrediction(comment, model, predItem);
                    predictionRepository.save(prediction);
                    predictionsCreated++;
                    hasAnyPrediction = true;
                }

                if (hasAnyPrediction) {
                    comment.markEvaluated();
                    commentRepository.save(comment);
                }
            }
        }

        return new DatasetImportResponse(
                videosCreated,
                commentsCreated,
                predictionsCreated,
                predictionsSkipped,
                commentIdByExternalId
        );
    }

    private ModelPrediction buildPrediction(
            Comment comment,
            ModelRegistry model,
            DatasetImportRequest.PredictionImportItem item
    ) {
        if (item.executionStatus() == ExecutionStatus.SUCCESS) {
            if (item.predictedLabel() == null) {
                throw new IllegalArgumentException(
                        "predictedLabel is required when executionStatus is SUCCESS for model: " + item.modelKey()
                );
            }
            return ModelPrediction.success(
                    comment,
                    model,
                    null,
                    item.pipelineVersion(),
                    item.predictedLabel(),
                    item.confidenceScore(),
                    item.reasoning(),
                    item.featureAttributions(),
                    item.latencyMs()
            );
        }

        return ModelPrediction.failure(
                comment,
                model,
                null,
                item.pipelineVersion(),
                item.executionStatus(),
                item.latencyMs(),
                item.errorCode(),
                item.errorMessage()
        );
    }
}