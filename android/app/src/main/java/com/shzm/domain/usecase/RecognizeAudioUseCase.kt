package com.shzm.domain.usecase

import com.shzm.domain.model.HistoryItem
import com.shzm.domain.model.RecognitionResult
import com.shzm.domain.repository.HistoryRepository
import com.shzm.domain.repository.RecognitionRepository

class RecognizeAudioUseCase(
    private val recognitionRepository: RecognitionRepository,
    private val historyRepository: HistoryRepository
) {
    suspend operator fun invoke(wavBytes: ByteArray): RecognitionResult {
        val result = recognitionRepository.recognizeAudio(wavBytes)
        if (result is RecognitionResult.Success) {
            val song = result.song
            historyRepository.saveHistory(
                HistoryItem(
                    songId = song.id,
                    title = song.title,
                    artistNames = song.artistNames.joinToString(", "),
                    albumTitle = song.albumTitle,
                    artworkUrl = song.artworkUrl,
                    confidence = result.confidence,
                    recognizedAt = result.timestamp
                )
            )
        }
        return result
    }
}
