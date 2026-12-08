package br.ufu.facom.controlplane.domain;

import br.ufu.facom.controlplane.exception.InvalidStateTransitionException;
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
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "comments")
@EntityListeners(AuditingEntityListener.class)
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_comment_id", nullable = false, unique = true, length = 128)
    private String externalCommentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "video_id", nullable = false)
    private Video video;

    @Column(name = "text_content", nullable = false, columnDefinition = "TEXT")
    private String textContent;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CommentStatus status = CommentStatus.PENDING_INFERENCE;

    @Enumerated(EnumType.STRING)
    @Column(name = "ground_truth_label", length = 32)
    private RiskLabel groundTruthLabel;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Comment() {
    }

    public Comment(String externalCommentId, Video video, String textContent) {
        this.externalCommentId = Objects.requireNonNull(externalCommentId, "externalCommentId must not be null");
        this.video = Objects.requireNonNull(video, "video must not be null");
        this.textContent = Objects.requireNonNull(textContent, "textContent must not be null");
        this.status = CommentStatus.PENDING_INFERENCE;
    }

    public void markEvaluated() {
        if (this.status == CommentStatus.PENDING_INFERENCE) {
            this.status = CommentStatus.EVALUATED;
        }
    }

    public ClinicalAuditLog arbitrate(RiskLabel assignedLabel, String reviewerId, String notes) {
        Objects.requireNonNull(assignedLabel, "assignedLabel must not be null");
        if (reviewerId == null || reviewerId.isBlank()) {
            throw new IllegalArgumentException("reviewerId must not be blank");
        }
        if (this.status == CommentStatus.PENDING_INFERENCE) {
            throw new InvalidStateTransitionException(
                    "Cannot arbitrate comment in PENDING_INFERENCE state; run inference first"
            );
        }

        CommentStatus previousStatus = this.status;
        RiskLabel previousLabel = this.groundTruthLabel;

        this.status = CommentStatus.ARBITRATED;
        this.groundTruthLabel = assignedLabel;

        return new ClinicalAuditLog(
                this,
                reviewerId.trim(),
                previousStatus,
                previousLabel,
                assignedLabel,
                notes
        );
    }

    public Long getId() {
        return id;
    }

    public String getExternalCommentId() {
        return externalCommentId;
    }

    public Video getVideo() {
        return video;
    }

    public String getTextContent() {
        return textContent;
    }

    public CommentStatus getStatus() {
        return status;
    }

    public RiskLabel getGroundTruthLabel() {
        return groundTruthLabel;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}