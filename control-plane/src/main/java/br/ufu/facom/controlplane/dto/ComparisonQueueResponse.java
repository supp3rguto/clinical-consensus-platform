package br.ufu.facom.controlplane.dto;

import br.ufu.facom.controlplane.domain.CommentStatus;
import br.ufu.facom.controlplane.domain.RiskLabel;

import java.util.List;
import java.util.Map;

public record ComparisonQueueResponse(
        List<String> selectedModels,
        int totalMatchedComments,
        int unanimousCount,
        int divergentCount,
        int incompleteCount,
        List<ComparisonQueueItem> items
) {
    public record ComparisonQueueItem(
            Long commentId,
            String externalCommentId,
            String externalVideoId,
            String videoTitle,
            String textContent,
            CommentStatus status,
            RiskLabel groundTruthLabel,
            AgreementState agreementState,
            List<RiskLabel> distinctPredictedLabels,
            Map<String, CommentDetailResponse.PredictionSummary> predictionsByModel
    ) {
    }
}