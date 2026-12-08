package br.ufu.facom.controlplane.controller;

import br.ufu.facom.controlplane.dto.ModelRegistryResponse;
import br.ufu.facom.controlplane.repository.ModelRegistryRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/models")
public class ModelRegistryController {

    private final ModelRegistryRepository modelRegistryRepository;

    public ModelRegistryController(ModelRegistryRepository modelRegistryRepository) {
        this.modelRegistryRepository = modelRegistryRepository;
    }

    @GetMapping
    public List<ModelRegistryResponse> listActiveModels() {
        return modelRegistryRepository.findByActiveTrueOrderByFamilyAscDisplayNameAsc().stream()
                .map(ModelRegistryResponse::from)
                .toList();
    }
}