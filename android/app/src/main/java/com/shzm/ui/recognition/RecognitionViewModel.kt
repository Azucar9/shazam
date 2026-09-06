package com.shzm.ui.recognition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shzm.audio.AudioRecorder
import com.shzm.domain.model.RecognitionResult
import com.shzm.domain.model.Song
import com.shzm.domain.usecase.RecognizeAudioUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface RecognitionUiState {
    data object Idle : RecognitionUiState
    data class Listening(val amplitude: Float = 0f, val elapsedSeconds: Int = 0) : RecognitionUiState
    data object Processing : RecognitionUiState
    data class Matched(val song: Song, val confidence: Float, val offsetSeconds: Double?) : RecognitionUiState
    data class NoMatch(val reason: String) : RecognitionUiState
    data class Error(val message: String) : RecognitionUiState
}

class RecognitionViewModel(
    private val audioRecorder: AudioRecorder,
    private val recognizeAudioUseCase: RecognizeAudioUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<RecognitionUiState>(RecognitionUiState.Idle)
    val uiState: StateFlow<RecognitionUiState> = _uiState.asStateFlow()

    private var recordingJob: Job? = null
    private var timerJob: Job? = null

    fun startListening(durationSeconds: Int = 5) {
        if (_uiState.value is RecognitionUiState.Listening || _uiState.value is RecognitionUiState.Processing) {
            return
        }

        _uiState.value = RecognitionUiState.Listening(amplitude = 0f, elapsedSeconds = 0)

        // Track amplitude and elapsed seconds
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var elapsed = 0
            while (elapsed < durationSeconds && _uiState.value is RecognitionUiState.Listening) {
                delay(1000)
                elapsed++
                val currentAmp = audioRecorder.amplitude.value
                _uiState.value = RecognitionUiState.Listening(amplitude = currentAmp, elapsedSeconds = elapsed)
            }
        }

        recordingJob?.cancel()
        recordingJob = viewModelScope.launch {
            try {
                val wavBytes = audioRecorder.recordSnippet(durationSeconds)
                timerJob?.cancel()
                _uiState.value = RecognitionUiState.Processing

                val result = recognizeAudioUseCase(wavBytes)
                _uiState.value = when (result) {
                    is RecognitionResult.Success -> RecognitionUiState.Matched(
                        song = result.song,
                        confidence = result.confidence,
                        offsetSeconds = result.offsetSeconds
                    )
                    is RecognitionResult.NoMatch -> RecognitionUiState.NoMatch(result.reason)
                    is RecognitionResult.Error -> RecognitionUiState.Error(result.message)
                }
            } catch (e: Exception) {
                timerJob?.cancel()
                _uiState.value = RecognitionUiState.Error(e.localizedMessage ?: "Recording failed")
            }
        }
    }

    fun cancelListening() {
        timerJob?.cancel()
        recordingJob?.cancel()
        audioRecorder.cancel()
        _uiState.value = RecognitionUiState.Idle
    }

    fun reset() {
        cancelListening()
        _uiState.value = RecognitionUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        cancelListening()
    }
}
