package br.ufu.facom.controlplane.dto;

import br.ufu.facom.controlplane.domain.ModelFamily;
import br.ufu.facom.controlplane.domain.ModelRegistry;

import java.util.Map;

public record ModelRegistryResponse(
        Long id,
        String modelKey,
        String displayName,
        ModelFamily family,
        String provider,
        String version,
        boolean active,
        Map<String, Object> metadata
) {
    public static ModelRegistryResponse from(ModelRegistry model) {
        return new ModelRegistryResponse(
                model.getId(),
                model.getModelKey(),
                model.getDisplayName(),
                model.getFamily(),
                model.getProvider(),
                model.getVersion(),
                model.isActive(),
                model.getMetadata()
        );
    }
}