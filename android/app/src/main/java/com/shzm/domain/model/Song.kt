package com.shzm.domain.model

data class Song(
    val id: String,
    val publicId: String = id,
    val title: String,
    val artistNames: List<String>,
    val albumTitle: String? = null,
    val artworkUrl: String? = null,
    val releaseDate: String? = null,
    val durationMs: Int? = null
)
