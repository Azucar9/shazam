package com.shzm.album.dto;

import com.shzm.album.domain.Album;

import java.time.LocalDate;
import java.util.UUID;

public record AlbumDto(
        UUID id,
        String title,
        String artworkUrl,
        LocalDate releaseDate
) {
    public static AlbumDto from(Album album) {
        if (album == null) {
            return null;
        }
        return new AlbumDto(album.publicId(), album.title(), album.artworkUrl(), album.releaseDate());
    }
}
