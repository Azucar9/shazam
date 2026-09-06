package com.shzm.song.dto;

import com.shzm.album.dto.AlbumDto;
import com.shzm.artist.dto.ArtistDto;
import com.shzm.song.domain.FingerprintStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SongDetailDto(
        UUID id,
        String title,
        List<ArtistDto> artists,
        AlbumDto album,
        Integer durationMs,
        FingerprintStatus fingerprintStatus,
        Integer fingerprintCount,
        Instant createdAt
) {}
