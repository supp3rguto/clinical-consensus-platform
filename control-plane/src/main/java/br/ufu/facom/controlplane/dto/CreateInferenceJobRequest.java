package br.ufu.facom.controlplane.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record CreateInferenceJobRequest(
        List<Long> commentIds,
        @NotEmpty(message = "modelKeys must not be empty")
        List<String> modelKeys,
        @NotBlank(message = "pipelineVersion is required")
        String pipelineVersion
) {
}