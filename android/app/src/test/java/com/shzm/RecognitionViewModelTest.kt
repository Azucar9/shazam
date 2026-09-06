package com.shzm

import com.shzm.audio.AudioRecorder
import com.shzm.domain.model.RecognitionResult
import com.shzm.domain.model.Song
import com.shzm.domain.usecase.RecognizeAudioUseCase
import com.shzm.ui.recognition.RecognitionUiState
import com.shzm.ui.recognition.RecognitionViewModel
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecognitionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val audioRecorder = mockk<AudioRecorder>(relaxed = true)
    private val recognizeAudioUseCase = mockk<RecognizeAudioUseCase>()

    private lateinit var viewModel: RecognitionViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { audioRecorder.amplitude } returns MutableStateFlow(0.4f)
        viewModel = RecognitionViewModel(audioRecorder, recognizeAudioUseCase)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testInitialStateIsIdle() {
        assertEquals(RecognitionUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun testSuccessfulRecognitionFlow() = runTest(testDispatcher) {
        val dummyWav = ByteArray(100)
        val song = Song(
            id = "uuid-1",
            publicId = "uuid-1",
            title = "Test Track",
            artistNames = listOf("Artist"),
            albumTitle = "Album"
        )

        coEvery { audioRecorder.recordSnippet(any()) } returns dummyWav
        coEvery { recognizeAudioUseCase(dummyWav) } returns RecognitionResult.Success(
            song = song,
            confidence = 0.95f,
            offsetSeconds = 12.5
        )

        viewModel.startListening(durationSeconds = 1)
        assertTrue(viewModel.uiState.value is RecognitionUiState.Listening)

        advanceUntilIdle()

        val finalState = viewModel.uiState.value
        assertTrue(finalState is RecognitionUiState.Matched)
        val matched = finalState as RecognitionUiState.Matched
        assertEquals("Test Track", matched.song.title)
        assertEquals(0.95f, matched.confidence)
    }

    @Test
    fun testNoMatchFlow() = runTest(testDispatcher) {
        val dummyWav = ByteArray(100)

        coEvery { audioRecorder.recordSnippet(any()) } returns dummyWav
        coEvery { recognizeAudioUseCase(dummyWav) } returns RecognitionResult.NoMatch("No confident match found")

        viewModel.startListening(durationSeconds = 1)
        advanceUntilIdle()

        val finalState = viewModel.uiState.value
        assertTrue(finalState is RecognitionUiState.NoMatch)
        assertEquals("No confident match found", (finalState as RecognitionUiState.NoMatch).reason)
    }

    @Test
    fun testResetReturnsToIdle() {
        viewModel.reset()
        assertEquals(RecognitionUiState.Idle, viewModel.uiState.value)
    }
}
