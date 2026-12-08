package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.ClinicalAuditLog;
import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.ModelPrediction;
import br.ufu.facom.controlplane.domain.RiskLabel;
import br.ufu.facom.controlplane.dto.AuditLogResponse;
import br.ufu.facom.controlplane.dto.CommentDetailResponse;
import br.ufu.facom.controlplane.exception.ResourceNotFoundException;
import br.ufu.facom.controlplane.repository.ClinicalAuditLogRepository;
import br.ufu.facom.controlplane.repository.CommentRepository;
import br.ufu.facom.controlplane.repository.ModelPredictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClinicalArbitrationService {

    private final CommentRepository commentRepository;
    private final ModelPredictionRepository predictionRepository;
    private final ClinicalAuditLogRepository auditLogRepository;

    public ClinicalArbitrationService(
            CommentRepository commentRepository,
            ModelPredictionRepository predictionRepository,
            ClinicalAuditLogRepository auditLogRepository
    ) {
        this.commentRepository = commentRepository;
        this.predictionRepository = predictionRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(readOnly = true)
    public CommentDetailResponse getCommentDetail(Long commentId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));
        List<ModelPrediction> predictions = predictionRepository.findByCommentId(commentId);
        return CommentDetailResponse.from(comment, predictions);
    }

    @Transactional
    public AuditLogResponse arbitrate(Long commentId, RiskLabel assignedLabel, String reviewerId, String notes) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found: " + commentId));

        ClinicalAuditLog auditEntry = comment.arbitrate(assignedLabel, reviewerId, notes);
        commentRepository.save(comment);
        ClinicalAuditLog saved = auditLogRepository.save(auditEntry);
        return AuditLogResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditTrail(Long commentId) {
        if (!commentRepository.existsById(commentId)) {
            throw new ResourceNotFoundException("Comment not found: " + commentId);
        }
        return auditLogRepository.findByCommentIdOrderByOccurredAtDesc(commentId).stream()
                .map(AuditLogResponse::from)
                .toList();
    }
}