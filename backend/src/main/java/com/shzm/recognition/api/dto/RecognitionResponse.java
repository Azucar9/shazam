package com.shzm.recognition.api.dto;

import com.shzm.song.dto.SongDto;

import java.time.Instant;
import java.util.UUID;

public record RecognitionResponse(
        UUID recognitionId,
        String status,
        SongDto song,
        Double confidence,
        Instant recognizedAt
) {
    public static RecognitionResponse matched(UUID recognitionId, SongDto song, Double confidence) {
        return new RecognitionResponse(recognitionId, "MATCHED", song, confidence, Instant.now());
    }

    public static RecognitionResponse noMatch(UUID recognitionId) {
        return new RecognitionResponse(recognitionId, "NO_MATCH", null, null, Instant.now());
    }
}
