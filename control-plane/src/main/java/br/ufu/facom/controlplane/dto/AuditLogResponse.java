package br.ufu.facom.controlplane.dto;

import br.ufu.facom.controlplane.domain.ClinicalAuditLog;
import br.ufu.facom.controlplane.domain.CommentStatus;
import br.ufu.facom.controlplane.domain.RiskLabel;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        Long commentId,
        String reviewerId,
        CommentStatus previousStatus,
        RiskLabel previousLabel,
        RiskLabel assignedLabel,
        String notes,
        Instant occurredAt
) {
    public static AuditLogResponse from(ClinicalAuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getComment().getId(),
                log.getReviewerId(),
                log.getPreviousStatus(),
                log.getPreviousLabel(),
                log.getAssignedLabel(),
                log.getNotes(),
                log.getOccurredAt()
        );
    }
}