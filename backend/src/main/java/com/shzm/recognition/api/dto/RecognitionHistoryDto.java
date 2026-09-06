package com.shzm.recognition.api.dto;

import com.shzm.song.dto.SongDto;

import java.time.Instant;
import java.util.UUID;

public record RecognitionHistoryDto(
        UUID id,
        String status,
        Double confidence,
        Instant recognizedAt,
        SongDto song
) {}
