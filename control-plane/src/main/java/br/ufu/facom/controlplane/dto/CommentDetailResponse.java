package br.ufu.facom.controlplane.dto;

import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.CommentStatus;
import br.ufu.facom.controlplane.domain.ExecutionStatus;
import br.ufu.facom.controlplane.domain.ModelFamily;
import br.ufu.facom.controlplane.domain.ModelPrediction;
import br.ufu.facom.controlplane.domain.RiskLabel;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record CommentDetailResponse(
        Long id,
        String externalCommentId,
        String externalVideoId,
        String videoTitle,
        String textContent,
        CommentStatus status,
        RiskLabel groundTruthLabel,
        Instant createdAt,
        Instant updatedAt,
        List<PredictionSummary> predictions
) {
    public record PredictionSummary(
            Long id,
            String modelKey,
            String modelDisplayName,
            ModelFamily modelFamily,
            String pipelineVersion,
            ExecutionStatus executionStatus,
            RiskLabel predictedLabel,
            Double confidenceScore,
            String reasoning,
            Map<String, Object> featureAttributions,
            int latencyMs,
            String errorCode,
            String errorMessage
    ) {
        public static PredictionSummary from(ModelPrediction prediction) {
            return new PredictionSummary(
                    prediction.getId(),
                    prediction.getModel().getModelKey(),
                    prediction.getModel().getDisplayName(),
                    prediction.getModel().getFamily(),
                    prediction.getPipelineVersion(),
                    prediction.getExecutionStatus(),
                    prediction.getPredictedLabel(),
                    prediction.getConfidenceScore(),
                    prediction.getReasoning(),
                    prediction.getFeatureAttributions(),
                    prediction.getLatencyMs(),
                    prediction.getErrorCode(),
                    prediction.getErrorMessage()
            );
        }
    }

    public static CommentDetailResponse from(Comment comment, List<ModelPrediction> predictions) {
        return new CommentDetailResponse(
                comment.getId(),
                comment.getExternalCommentId(),
                comment.getVideo().getExternalVideoId(),
                comment.getVideo().getTitle(),
                comment.getTextContent(),
                comment.getStatus(),
                comment.getGroundTruthLabel(),
                comment.getCreatedAt(),
                comment.getUpdatedAt(),
                predictions.stream().map(PredictionSummary::from).toList()
        );
    }
}