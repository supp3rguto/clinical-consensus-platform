package br.ufu.facom.controlplane.dto;

import br.ufu.facom.controlplane.domain.ExecutionStatus;
import br.ufu.facom.controlplane.domain.RiskLabel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

public record DatasetImportRequest(
        @NotEmpty(message = "videos list must not be empty")
        @Valid
        List<VideoImportItem> videos
) {
    public record VideoImportItem(
            @NotBlank(message = "externalVideoId is required")
            String externalVideoId,
            @NotBlank(message = "title is required")
            String title,
            String channelName,
            String searchQuery,
            @Min(0)
            Long viewCountAtCapture,
            String selectionCriteria,
            @NotEmpty(message = "comments list must not be empty")
            @Valid
            List<CommentImportItem> comments
    ) {
    }

    public record CommentImportItem(
            @NotBlank(message = "externalCommentId is required")
            String externalCommentId,
            @NotBlank(message = "textContent is required")
            String textContent,
            @Valid
            List<PredictionImportItem> predictions
    ) {
    }

    public record PredictionImportItem(
            @NotBlank(message = "modelKey is required")
            String modelKey,
            @NotBlank(message = "pipelineVersion is required")
            String pipelineVersion,
            @NotNull(message = "executionStatus is required")
            ExecutionStatus executionStatus,
            RiskLabel predictedLabel,
            Double confidenceScore,
            String reasoning,
            Map<String, Object> featureAttributions,
            @Min(0)
            int latencyMs,
            String errorCode,
            String errorMessage
    ) {
    }
}