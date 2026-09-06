package com.shzm.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.shzm.domain.model.HistoryItem

@Entity(tableName = "recognition_history")
data class RecognitionHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val songId: String,
    val title: String,
    val artistNames: String,
    val albumTitle: String?,
    val artworkUrl: String?,
    val confidence: Float,
    val recognizedAt: Long
) {
    fun toDomain(): HistoryItem = HistoryItem(
        id = id,
        songId = songId,
        title = title,
        artistNames = artistNames,
        albumTitle = albumTitle,
        artworkUrl = artworkUrl,
        confidence = confidence,
        recognizedAt = recognizedAt
    )

    companion object {
        fun fromDomain(item: HistoryItem): RecognitionHistoryEntity = RecognitionHistoryEntity(
            id = item.id,
            songId = item.songId,
            title = item.title,
            artistNames = item.artistNames,
            albumTitle = item.albumTitle,
            artworkUrl = item.artworkUrl,
            confidence = item.confidence,
            recognizedAt = item.recognizedAt
        )
    }
}
