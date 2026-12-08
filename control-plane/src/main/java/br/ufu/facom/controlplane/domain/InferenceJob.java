package br.ufu.facom.controlplane.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "inference_jobs")
@EntityListeners(AuditingEntityListener.class)
public class InferenceJob {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private JobStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "target_model_keys", nullable = false, columnDefinition = "jsonb")
    private List<String> targetModelKeys = new ArrayList<>();

    @Column(name = "pipeline_version", nullable = false, length = 64)
    private String pipelineVersion;

    @Column(name = "total_expected_predictions", nullable = false)
    private int totalExpectedPredictions;

    @Column(name = "completed_predictions", nullable = false)
    private int completedPredictions;

    @Column(name = "failed_predictions", nullable = false)
    private int failedPredictions;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected InferenceJob() {
    }

    public InferenceJob(UUID id, List<String> targetModelKeys, String pipelineVersion, int totalExpectedPredictions) {
        this.id = id;
        this.status = JobStatus.QUEUED;
        this.targetModelKeys = new ArrayList<>(targetModelKeys);
        this.pipelineVersion = pipelineVersion;
        this.totalExpectedPredictions = totalExpectedPredictions;
        this.completedPredictions = 0;
        this.failedPredictions = 0;
    }

    public void recordSuccess() {
        this.completedPredictions++;
        updateCompletionStatus();
    }

    public void recordFailure() {
        this.failedPredictions++;
        updateCompletionStatus();
    }

    private void updateCompletionStatus() {
        int processed = this.completedPredictions + this.failedPredictions;
        if (processed < this.totalExpectedPredictions) {
            this.status = JobStatus.RUNNING;
            return;
        }
        this.completedAt = Instant.now();
        if (this.failedPredictions == 0) {
            this.status = JobStatus.COMPLETED;
        } else if (this.completedPredictions > 0) {
            this.status = JobStatus.PARTIAL_FAILURE;
        } else {
            this.status = JobStatus.FAILED;
        }
    }

    public UUID getId() {
        return id;
    }

    public JobStatus getStatus() {
        return status;
    }

    public List<String> getTargetModelKeys() {
        return targetModelKeys;
    }

    public String getPipelineVersion() {
        return pipelineVersion;
    }

    public int getTotalExpectedPredictions() {
        return totalExpectedPredictions;
    }

    public int getCompletedPredictions() {
        return completedPredictions;
    }

    public int getFailedPredictions() {
        return failedPredictions;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}