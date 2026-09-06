package com.shzm.recognition.api.dto;

public record SyncHistoryResponse(
        int syncedCount,
        int totalItems
) {}
