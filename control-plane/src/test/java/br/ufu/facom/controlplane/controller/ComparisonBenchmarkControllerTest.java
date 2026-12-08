package br.ufu.facom.controlplane.controller;

import br.ufu.facom.controlplane.dto.BenchmarkReportResponse;
import br.ufu.facom.controlplane.exception.GlobalExceptionHandler;
import br.ufu.facom.controlplane.exception.ResourceNotFoundException;
import br.ufu.facom.controlplane.service.ComparisonBenchmarkService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ComparisonBenchmarkController.class)
@Import(GlobalExceptionHandler.class)
class ComparisonBenchmarkControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ComparisonBenchmarkService analysisService;

    @Test
    void shouldReturnBenchmarkReportForSelectedModels() throws Exception {
        BenchmarkReportResponse report = new BenchmarkReportResponse(
                List.of("gpt-4o-mini", "gemini-3.5-flash-lite"),
                null,
                null,
                10,
                8,
                new BenchmarkReportResponse.SubsetConsensusSummary(10, 8, 2, 0, 0.8),
                List.of(),
                List.of()
        );

        when(analysisService.generateBenchmarkReport(
                List.of("gpt-4o-mini", "gemini-3.5-flash-lite"), null, null))
                .thenReturn(report);

        mockMvc.perform(get("/api/v1/analysis/benchmarks")
                        .param("models", "gpt-4o-mini", "gemini-3.5-flash-lite"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCommentsInScope").value(10))
                .andExpect(jsonPath("$.subsetConsensus.consensusRate").value(0.8));
    }

    @Test
    void shouldReturn400WhenModelsParameterIsMissing() throws Exception {
        mockMvc.perform(get("/api/v1/analysis/queue"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Missing Query Parameter"));
    }

    @Test
    void shouldReturn404WhenUnknownModelKeyIsRequested() throws Exception {
        when(analysisService.generateBenchmarkReport(List.of("unknown-model"), null, null))
                .thenThrow(new ResourceNotFoundException("Active registered models not found: unknown-model"));

        mockMvc.perform(get("/api/v1/analysis/benchmarks")
                        .param("models", "unknown-model"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }
}