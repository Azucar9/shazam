package com.shzm.recognition.api.dto;

import java.time.Instant;
import java.util.List;

public record SyncHistoryRequest(
        List<SyncHistoryItemDto> items
) {
    public record SyncHistoryItemDto(
            String songId,
            Float confidence,
            Instant recognizedAt
    ) {}
}
