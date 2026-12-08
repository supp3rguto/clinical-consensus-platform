package br.ufu.facom.controlplane.controller;

import br.ufu.facom.controlplane.domain.CommentStatus;
import br.ufu.facom.controlplane.domain.RiskLabel;
import br.ufu.facom.controlplane.dto.AuditLogResponse;
import br.ufu.facom.controlplane.exception.GlobalExceptionHandler;
import br.ufu.facom.controlplane.exception.InvalidStateTransitionException;
import br.ufu.facom.controlplane.exception.ResourceNotFoundException;
import br.ufu.facom.controlplane.service.ClinicalArbitrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClinicalArbitrationController.class)
@Import(GlobalExceptionHandler.class)
class ClinicalArbitrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClinicalArbitrationService arbitrationService;

    @Test
    void shouldReturnAuditLogWhenArbitrationSucceeds() throws Exception {
        AuditLogResponse response = new AuditLogResponse(
                10L,
                1L,
                "dr.fabiola",
                CommentStatus.EVALUATED,
                null,
                RiskLabel.INDICATOR,
                "Clinical confirmation",
                Instant.parse("2026-12-08T14:00:00Z")
        );

        when(arbitrationService.arbitrate(1L, RiskLabel.INDICATOR, "dr.fabiola", "Clinical confirmation"))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/comments/1/arbitrate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assignedLabel": "INDICATOR",
                                  "reviewerId": "dr.fabiola",
                                  "notes": "Clinical confirmation"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.assignedLabel").value("INDICATOR"))
                .andExpect(jsonPath("$.previousStatus").value("EVALUATED"));
    }

    @Test
    void shouldReturn409WhenCommentIsPendingInference() throws Exception {
        when(arbitrationService.arbitrate(2L, RiskLabel.IDEATION, "dr.fabiola", null))
                .thenThrow(new InvalidStateTransitionException("Cannot arbitrate comment in PENDING_INFERENCE state"));

        mockMvc.perform(post("/api/v1/comments/2/arbitrate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assignedLabel": "IDEATION",
                                  "reviewerId": "dr.fabiola"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Invalid State Transition"));
    }

    @Test
    void shouldReturn400WhenRequestPayloadIsInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/comments/1/arbitrate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assignedLabel": "IDEATION",
                                  "reviewerId": "   "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.errors.reviewerId").exists());
    }

    @Test
    void shouldReturn404WhenCommentDoesNotExist() throws Exception {
        when(arbitrationService.getCommentDetail(999L))
                .thenThrow(new ResourceNotFoundException("Comment not found: 999"));

        mockMvc.perform(get("/api/v1/comments/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }
}