package br.ufu.facom.controlplane.controller;

import br.ufu.facom.controlplane.dto.CreateInferenceJobRequest;
import br.ufu.facom.controlplane.dto.InferenceJobResponse;
import br.ufu.facom.controlplane.service.InferenceJobService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/jobs/inference")
public class InferenceJobController {

    private final InferenceJobService jobService;

    public InferenceJobController(InferenceJobService jobService) {
        this.jobService = jobService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public InferenceJobResponse createJob(@Valid @RequestBody CreateInferenceJobRequest request) {
        return jobService.createAndDispatch(request);
    }

    @GetMapping
    public List<InferenceJobResponse> listJobs() {
        return jobService.listJobs();
    }

    @GetMapping("/{jobId}")
    public InferenceJobResponse getJob(@PathVariable UUID jobId) {
        return jobService.getJob(jobId);
    }
}