package com.shzm.song.domain;

import org.springframework.data.relational.core.mapping.Table;

@Table("song_artists")
public record SongArtist(
        Long songId,
        Long artistId,
        String role
) {}
