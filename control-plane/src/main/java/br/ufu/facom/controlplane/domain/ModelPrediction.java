package br.ufu.facom.controlplane.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(
        name = "model_predictions",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_prediction_comment_model_version",
                columnNames = {"comment_id", "model_id", "pipeline_version"}
        )
)
@EntityListeners(AuditingEntityListener.class)
public class ModelPrediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "comment_id", nullable = false)
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "model_id", nullable = false)
    private ModelRegistry model;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private InferenceJob job;

    @Column(name = "pipeline_version", nullable = false, length = 64)
    private String pipelineVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_status", nullable = false, length = 24)
    private ExecutionStatus executionStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "predicted_label", length = 32)
    private RiskLabel predictedLabel;

    @Column(name = "confidence_score")
    private Double confidenceScore;

    @Column(name = "reasoning", columnDefinition = "TEXT")
    private String reasoning;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "feature_attributions", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> featureAttributions = new HashMap<>();

    @Column(name = "latency_ms", nullable = false)
    private int latencyMs;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ModelPrediction() {
    }

    public static ModelPrediction success(
            Comment comment,
            ModelRegistry model,
            InferenceJob job,
            String pipelineVersion,
            RiskLabel predictedLabel,
            Double confidenceScore,
            String reasoning,
            Map<String, Object> featureAttributions,
            int latencyMs
    ) {
        ModelPrediction prediction = new ModelPrediction();
        prediction.comment = comment;
        prediction.model = model;
        prediction.job = job;
        prediction.pipelineVersion = pipelineVersion;
        prediction.executionStatus = ExecutionStatus.SUCCESS;
        prediction.predictedLabel = predictedLabel;
        prediction.confidenceScore = confidenceScore;
        prediction.reasoning = reasoning;
        prediction.featureAttributions = featureAttributions != null
                ? new HashMap<>(featureAttributions)
                : new HashMap<>();
        prediction.latencyMs = latencyMs;
        return prediction;
    }

    public static ModelPrediction failure(
            Comment comment,
            ModelRegistry model,
            InferenceJob job,
            String pipelineVersion,
            ExecutionStatus executionStatus,
            int latencyMs,
            String errorCode,
            String errorMessage
    ) {
        ModelPrediction prediction = new ModelPrediction();
        prediction.comment = comment;
        prediction.model = model;
        prediction.job = job;
        prediction.pipelineVersion = pipelineVersion;
        prediction.executionStatus = executionStatus;
        prediction.latencyMs = latencyMs;
        prediction.errorCode = errorCode;
        prediction.errorMessage = errorMessage;
        return prediction;
    }

    public Long getId() {
        return id;
    }

    public Comment getComment() {
        return comment;
    }

    public ModelRegistry getModel() {
        return model;
    }

    public InferenceJob getJob() {
        return job;
    }

    public String getPipelineVersion() {
        return pipelineVersion;
    }

    public ExecutionStatus getExecutionStatus() {
        return executionStatus;
    }

    public RiskLabel getPredictedLabel() {
        return predictedLabel;
    }

    public Double getConfidenceScore() {
        return confidenceScore;
    }

    public String getReasoning() {
        return reasoning;
    }

    public Map<String, Object> getFeatureAttributions() {
        return featureAttributions;
    }

    public int getLatencyMs() {
        return latencyMs;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}