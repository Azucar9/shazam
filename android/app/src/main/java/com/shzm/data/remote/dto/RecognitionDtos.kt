package com.shzm.data.remote.dto

import com.google.gson.annotations.SerializedName

data class RecognitionResponseDto(
    @SerializedName("recognitionId") val recognitionId: String?,
    @SerializedName("status") val status: String,
    @SerializedName("confidence") val confidence: Double?,
    @SerializedName("song") val song: SongDto?,
    @SerializedName("matchOffsetSeconds") val matchOffsetSeconds: Double? = null,
    @SerializedName("recognizedAt") val recognizedAt: String? = null
)

data class SongDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("artist") val artist: String?,
    @SerializedName("album") val album: String?,
    @SerializedName("artworkUrl") val artworkUrl: String?,
    @SerializedName("durationMs") val durationMs: Int?,
    @SerializedName("fingerprintStatus") val fingerprintStatus: String?
)

data class SongDetailDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("artists") val artists: List<ArtistDto>? = null,
    @SerializedName("album") val album: AlbumDto? = null,
    @SerializedName("durationMs") val durationMs: Int? = null,
    @SerializedName("fingerprintStatus") val fingerprintStatus: String? = null,
    @SerializedName("fingerprintCount") val fingerprintCount: Int? = null,
    @SerializedName("createdAt") val createdAt: String? = null
)

data class ArtistDto(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String
)

data class AlbumDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("artworkUrl") val artworkUrl: String? = null,
    @SerializedName("releaseDate") val releaseDate: String? = null
)

data class RecognitionHistoryDto(
    @SerializedName("id") val id: String,
    @SerializedName("status") val status: String,
    @SerializedName("confidence") val confidence: Double? = null,
    @SerializedName("recognizedAt") val recognizedAt: String? = null,
    @SerializedName("song") val song: SongDto? = null
)

data class PageResponseDto<T>(
    @SerializedName("content") val content: List<T>,
    @SerializedName("page") val page: PageMetadataDto
)

data class PageMetadataDto(
    @SerializedName("number") val number: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalElements") val totalElements: Long,
    @SerializedName("totalPages") val totalPages: Int
)

data class CreateSongResponseDto(
    @SerializedName("songId") val songId: String,
    @SerializedName("jobId") val jobId: Long,
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String? = null
)

data class IngestionJobDto(
    @SerializedName("jobId") val jobId: Long,
    @SerializedName("songId") val songId: Long? = null,
    @SerializedName("status") val status: String,
    @SerializedName("attemptCount") val attemptCount: Int,
    @SerializedName("maxAttempts") val maxAttempts: Int,
    @SerializedName("lastError") val lastError: String? = null,
    @SerializedName("createdAt") val createdAt: String? = null,
    @SerializedName("updatedAt") val updatedAt: String? = null
)

data class SyncHistoryRequestDto(
    @SerializedName("items") val items: List<SyncHistoryItemDto>
)

data class SyncHistoryItemDto(
    @SerializedName("songId") val songId: String,
    @SerializedName("confidence") val confidence: Float?,
    @SerializedName("recognizedAt") val recognizedAt: String?
)

data class SyncHistoryResponseDto(
    @SerializedName("syncedCount") val syncedCount: Int,
    @SerializedName("totalItems") val totalItems: Int
)
