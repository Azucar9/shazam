package com.shzm.song.dto;

import com.shzm.song.domain.FingerprintStatus;

import java.util.UUID;

public record SongDto(
        UUID id,
        String title,
        String artist,
        String album,
        String artworkUrl,
        Integer durationMs,
        FingerprintStatus fingerprintStatus
) {}
