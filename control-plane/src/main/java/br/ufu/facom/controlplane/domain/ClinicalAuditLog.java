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
import org.hibernate.annotations.Immutable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@Immutable
@Table(name = "clinical_audit_logs")
@EntityListeners(AuditingEntityListener.class)
public class ClinicalAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "comment_id", nullable = false, updatable = false)
    private Comment comment;

    @Column(name = "reviewer_id", nullable = false, updatable = false, length = 128)
    private String reviewerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, updatable = false, length = 32)
    private CommentStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_label", updatable = false, length = 32)
    private RiskLabel previousLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "assigned_label", nullable = false, updatable = false, length = 32)
    private RiskLabel assignedLabel;

    @Column(name = "notes", updatable = false, columnDefinition = "TEXT")
    private String notes;

    @CreatedDate
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected ClinicalAuditLog() {
    }

    ClinicalAuditLog(
            Comment comment,
            String reviewerId,
            CommentStatus previousStatus,
            RiskLabel previousLabel,
            RiskLabel assignedLabel,
            String notes
    ) {
        this.comment = comment;
        this.reviewerId = reviewerId;
        this.previousStatus = previousStatus;
        this.previousLabel = previousLabel;
        this.assignedLabel = assignedLabel;
        this.notes = notes;
    }

    public Long getId() {
        return id;
    }

    public Comment getComment() {
        return comment;
    }

    public String getReviewerId() {
        return reviewerId;
    }

    public CommentStatus getPreviousStatus() {
        return previousStatus;
    }

    public RiskLabel getPreviousLabel() {
        return previousLabel;
    }

    public RiskLabel getAssignedLabel() {
        return assignedLabel;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}