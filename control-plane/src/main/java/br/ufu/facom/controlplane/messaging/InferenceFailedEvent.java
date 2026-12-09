package br.ufu.facom.controlplane.messaging;

import br.ufu.facom.controlplane.domain.ExecutionStatus;

import java.time.Instant;
import java.util.UUID;

public record InferenceFailedEvent(
        UUID jobId,
        Long commentId,
        String modelKey,
        String pipelineVersion,
        ExecutionStatus executionStatus,
        int latencyMs,
        String errorCode,
        String errorMessage,
        Instant failedAt
) {
}