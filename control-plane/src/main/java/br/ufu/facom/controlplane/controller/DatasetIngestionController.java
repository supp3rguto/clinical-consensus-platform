package br.ufu.facom.controlplane.controller;

import br.ufu.facom.controlplane.dto.DatasetImportRequest;
import br.ufu.facom.controlplane.dto.DatasetImportResponse;
import br.ufu.facom.controlplane.service.DatasetIngestionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/datasets")
public class DatasetIngestionController {

    private final DatasetIngestionService ingestionService;

    public DatasetIngestionController(DatasetIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    public DatasetImportResponse importDataset(@Valid @RequestBody DatasetImportRequest request) {
        return ingestionService.importDataset(request);
    }
}