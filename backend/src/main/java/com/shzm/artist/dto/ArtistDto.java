package com.shzm.artist.dto;

import com.shzm.artist.domain.Artist;

import java.util.UUID;

public record ArtistDto(
        UUID id,
        String name
) {
    public static ArtistDto from(Artist artist) {
        return new ArtistDto(artist.publicId(), artist.name());
    }
}
