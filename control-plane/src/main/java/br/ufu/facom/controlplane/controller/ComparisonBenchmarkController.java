package br.ufu.facom.controlplane.controller;

import br.ufu.facom.controlplane.domain.CommentStatus;
import br.ufu.facom.controlplane.dto.BenchmarkReportResponse;
import br.ufu.facom.controlplane.dto.ComparisonQueueResponse;
import br.ufu.facom.controlplane.service.ComparisonBenchmarkService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analysis")
public class ComparisonBenchmarkController {

    private final ComparisonBenchmarkService analysisService;

    public ComparisonBenchmarkController(ComparisonBenchmarkService analysisService) {
        this.analysisService = analysisService;
    }

    @GetMapping("/queue")
    public ComparisonQueueResponse getComparisonQueue(
            @RequestParam("models") List<String> models,
            @RequestParam(name = "divergentOnly", defaultValue = "false") boolean divergentOnly,
            @RequestParam(name = "status", required = false) CommentStatus status,
            @RequestParam(name = "videoId", required = false) String externalVideoId,
            @RequestParam(name = "pipelineVersion", required = false) String pipelineVersion
    ) {
        return analysisService.getComparisonQueue(
                models,
                divergentOnly,
                status,
                externalVideoId,
                pipelineVersion
        );
    }

    @GetMapping("/benchmarks")
    public BenchmarkReportResponse getBenchmarkReport(
            @RequestParam("models") List<String> models,
            @RequestParam(name = "videoId", required = false) String externalVideoId,
            @RequestParam(name = "pipelineVersion", required = false) String pipelineVersion
    ) {
        return analysisService.generateBenchmarkReport(
                models,
                externalVideoId,
                pipelineVersion
        );
    }
}