package br.ufu.facom.controlplane.dto;

import br.ufu.facom.controlplane.domain.RiskLabel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ArbitrationRequest(
        @NotNull(message = "assignedLabel is required")
        RiskLabel assignedLabel,
        @NotBlank(message = "reviewerId is required")
        String reviewerId,
        String notes
) {
}