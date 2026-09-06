package com.shzm.ingestion.api.dto;

import java.util.UUID;

public record CreateSongResponse(
        UUID songId,
        Long jobId,
        String status,
        String message
) {}
