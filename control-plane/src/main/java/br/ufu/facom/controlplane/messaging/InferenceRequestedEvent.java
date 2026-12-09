package br.ufu.facom.controlplane.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InferenceRequestedEvent(
        UUID jobId,
        Long commentId,
        String externalCommentId,
        String textContent,
        String pipelineVersion,
        List<String> targetModels,
        Instant requestedAt
) {
}