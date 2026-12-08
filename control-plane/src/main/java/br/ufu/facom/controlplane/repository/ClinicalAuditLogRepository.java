package br.ufu.facom.controlplane.repository;

import br.ufu.facom.controlplane.domain.ClinicalAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClinicalAuditLogRepository extends JpaRepository<ClinicalAuditLog, Long> {
    List<ClinicalAuditLog> findByCommentIdOrderByOccurredAtDesc(Long commentId);
}