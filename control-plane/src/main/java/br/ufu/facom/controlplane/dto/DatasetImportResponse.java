package br.ufu.facom.controlplane.dto;

import java.util.Map;

public record DatasetImportResponse(
        int videosCreated,
        int commentsCreated,
        int predictionsCreated,
        int predictionsSkipped,
        Map<String, Long> commentIdByExternalId
) {
}