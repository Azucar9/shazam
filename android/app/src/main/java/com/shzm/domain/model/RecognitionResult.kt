package com.shzm.domain.model

sealed interface RecognitionResult {
    data class Success(
        val song: Song,
        val confidence: Float,
        val offsetSeconds: Double? = null,
        val timestamp: Long = System.currentTimeMillis()
    ) : RecognitionResult

    data class NoMatch(
        val reason: String = "No confident match found"
    ) : RecognitionResult

    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : RecognitionResult
}
