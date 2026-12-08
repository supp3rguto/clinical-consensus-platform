package br.ufu.facom.controlplane.controller;

import br.ufu.facom.controlplane.dto.ArbitrationRequest;
import br.ufu.facom.controlplane.dto.AuditLogResponse;
import br.ufu.facom.controlplane.dto.CommentDetailResponse;
import br.ufu.facom.controlplane.service.ClinicalArbitrationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/comments")
public class ClinicalArbitrationController {

    private final ClinicalArbitrationService arbitrationService;

    public ClinicalArbitrationController(ClinicalArbitrationService arbitrationService) {
        this.arbitrationService = arbitrationService;
    }

    @GetMapping("/{commentId}")
    public CommentDetailResponse getComment(@PathVariable Long commentId) {
        return arbitrationService.getCommentDetail(commentId);
    }

    @PostMapping("/{commentId}/arbitrate")
    public AuditLogResponse arbitrate(
            @PathVariable Long commentId,
            @Valid @RequestBody ArbitrationRequest request
    ) {
        return arbitrationService.arbitrate(
                commentId,
                request.assignedLabel(),
                request.reviewerId(),
                request.notes()
        );
    }

    @GetMapping("/{commentId}/audit-trail")
    public List<AuditLogResponse> getAuditTrail(@PathVariable Long commentId) {
        return arbitrationService.getAuditTrail(commentId);
    }
}