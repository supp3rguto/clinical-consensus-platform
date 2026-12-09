package br.ufu.facom.controlplane.dto;

import br.ufu.facom.controlplane.domain.InferenceJob;
import br.ufu.facom.controlplane.domain.JobStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InferenceJobResponse(
        UUID id,
        JobStatus status,
        List<String> targetModelKeys,
        String pipelineVersion,
        int totalExpectedPredictions,
        int completedPredictions,
        int failedPredictions,
        Instant createdAt,
        Instant completedAt
) {
    public static InferenceJobResponse from(InferenceJob job) {
        return new InferenceJobResponse(
                job.getId(),
                job.getStatus(),
                job.getTargetModelKeys(),
                job.getPipelineVersion(),
                job.getTotalExpectedPredictions(),
                job.getCompletedPredictions(),
                job.getFailedPredictions(),
                job.getCreatedAt(),
                job.getCompletedAt()
        );
    }
}