package com.shzm.data.repository

import com.google.gson.Gson
import com.shzm.data.remote.NetworkClient
import com.shzm.data.remote.dto.ProblemDetailDto
import com.shzm.domain.model.RecognitionResult
import com.shzm.domain.model.Song
import com.shzm.domain.repository.RecognitionRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class RecognitionRepositoryImpl(
    private val networkClient: NetworkClient,
    private val gson: Gson = Gson()
) : RecognitionRepository {

    override suspend fun recognizeAudio(wavBytes: ByteArray): RecognitionResult {
        return try {
            val requestBody = wavBytes.toRequestBody("audio/wav".toMediaType())
            val audioPart = MultipartBody.Part.createFormData("audio", "snippet.wav", requestBody)

            val response = networkClient.getApi().recognize(audioPart)

            if (response.isSuccessful) {
                val body = response.body() ?: return RecognitionResult.Error("Empty server response")
                if (body.status.equals("MATCHED", ignoreCase = true) && body.song != null) {
                    val songDto = body.song
                    val artists = if (!songDto.artist.isNullOrBlank()) listOf(songDto.artist) else listOf("Unknown Artist")
                    val song = Song(
                        id = songDto.id,
                        publicId = songDto.id,
                        title = songDto.title,
                        artistNames = artists,
                        albumTitle = songDto.album,
                        artworkUrl = songDto.artworkUrl,
                        releaseDate = null,
                        durationMs = songDto.durationMs
                    )
                    RecognitionResult.Success(
                        song = song,
                        confidence = body.confidence?.toFloat() ?: 0f,
                        offsetSeconds = body.matchOffsetSeconds
                    )
                } else {
                    RecognitionResult.NoMatch("No confident match found for this audio clip")
                }
            } else {
                val errorBody = response.errorBody()?.string()
                val message = try {
                    val problem = gson.fromJson(errorBody, ProblemDetailDto::class.java)
                    problem.detail ?: problem.title ?: "Server error (${response.code()})"
                } catch (_: Exception) {
                    "Error identifying song (HTTP ${response.code()})"
                }
                RecognitionResult.Error(message)
            }
        } catch (e: Exception) {
            RecognitionResult.Error(
                message = e.localizedMessage ?: "Network connection failed. Please verify server address in Settings.",
                cause = e
            )
        }
    }
}
