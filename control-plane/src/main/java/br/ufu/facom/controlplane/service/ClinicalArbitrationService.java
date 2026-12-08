package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.ClinicalAuditLog;
import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.RiskLabel;
import br.ufu.facom.controlplane.exception.ResourceNotFoundException;
import br.ufu.facom.controlplane.repository.ClinicalAuditLogRepository;
import br.ufu.facom.controlplane.repository.CommentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClinicalArbitrationService {

    private final CommentRepository commentRepository;
    private final ClinicalAuditLogRepository auditLogRepository;

    public ClinicalArbitrationService(
            CommentRepository commentRepository,
            ClinicalAuditLogRepository auditLogRepository
    ) {
        this.commentRepository = commentRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public ClinicalAuditLog arbitrate(Long commentId, RiskLabel assignedLabel, String reviewerId, String notes) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));

        ClinicalAuditLog auditEntry = comment.arbitrate(assignedLabel, reviewerId, notes);
        commentRepository.save(comment);
        return auditLogRepository.save(auditEntry);
    }

    @Transactional(readOnly = true)
    public List<ClinicalAuditLog> getAuditTrail(Long commentId) {
        if (!commentRepository.existsById(commentId)) {
            throw new ResourceNotFoundException("Comment not found: " + commentId);
        }
        return auditLogRepository.findByCommentIdOrderByOccurredAtDesc(commentId);
    }
}