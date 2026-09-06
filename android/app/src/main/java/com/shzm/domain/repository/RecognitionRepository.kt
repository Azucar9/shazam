package com.shzm.domain.repository

import com.shzm.domain.model.RecognitionResult

interface RecognitionRepository {
    suspend fun recognizeAudio(wavBytes: ByteArray): RecognitionResult
}
