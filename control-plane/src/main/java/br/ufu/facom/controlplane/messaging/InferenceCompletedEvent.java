package br.ufu.facom.controlplane.messaging;

import br.ufu.facom.controlplane.domain.RiskLabel;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record InferenceCompletedEvent(
        UUID jobId,
        Long commentId,
        String modelKey,
        String pipelineVersion,
        RiskLabel predictedLabel,
        Double confidenceScore,
        String reasoning,
        Map<String, Object> featureAttributions,
        int latencyMs,
        Instant completedAt
) {
}