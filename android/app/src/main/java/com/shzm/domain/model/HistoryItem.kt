package com.shzm.domain.model

data class HistoryItem(
    val id: Long = 0,
    val songId: String,
    val title: String,
    val artistNames: String,
    val albumTitle: String? = null,
    val artworkUrl: String? = null,
    val confidence: Float,
    val recognizedAt: Long = System.currentTimeMillis()
)
