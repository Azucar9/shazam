package com.shzm.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

class AudioRecorder(
    private val sampleRate: Int = DEFAULT_SAMPLE_RATE
) {
    companion object {
        const val DEFAULT_SAMPLE_RATE = 11025
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private var audioRecord: AudioRecord? = null

    @SuppressLint("MissingPermission")
    suspend fun recordSnippet(durationSeconds: Int = 5): ByteArray = withContext(Dispatchers.IO) {
        val minBufferSize = AudioRecord.getMinBufferSize(sampleRate, CHANNEL_CONFIG, AUDIO_FORMAT)
        val bufferSize = maxOf(minBufferSize, sampleRate * 2) // 1 second buffer

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            bufferSize
        )
        audioRecord = recorder

        val totalExpectedSamples = sampleRate * durationSeconds
        val pcmData = ShortArray(totalExpectedSamples)
        var samplesReadTotal = 0

        val readBuffer = ShortArray(1024)

        try {
            recorder.startRecording()
            _isRecording.value = true

            while (_isRecording.value && samplesReadTotal < totalExpectedSamples) {
                val toRead = minOf(readBuffer.size, totalExpectedSamples - samplesReadTotal)
                val read = recorder.read(readBuffer, 0, toRead)

                if (read > 0) {
                    System.arraycopy(readBuffer, 0, pcmData, samplesReadTotal, read)
                    samplesReadTotal += read

                    // Calculate RMS amplitude for UI visualizer
                    var sumSquare = 0.0
                    for (i in 0 until read) {
                        sumSquare += readBuffer[i] * readBuffer[i]
                    }
                    val rms = sqrt(sumSquare / read)
                    val normalizedAmp = (rms / 32768.0).toFloat().coerceIn(0f, 1f)
                    _amplitude.value = normalizedAmp
                }
            }
        } finally {
            _isRecording.value = false
            _amplitude.value = 0f
            try {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
                recorder.release()
            } catch (_: Exception) {
            }
            audioRecord = null
        }

        val actualSamples = if (samplesReadTotal < totalExpectedSamples) {
            pcmData.copyOf(samplesReadTotal)
        } else {
            pcmData
        }

        createWavBytes(actualSamples, sampleRate)
    }

    fun cancel() {
        _isRecording.value = false
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
    }

    private fun createWavBytes(samples: ShortArray, sampleRate: Int): ByteArray {
        val totalDataLen = samples.size * 2
        val totalLen = totalDataLen + 36

        val byteBuffer = ByteBuffer.allocate(44 + totalDataLen).order(ByteOrder.LITTLE_ENDIAN)

        // RIFF chunk
        byteBuffer.put('R'.code.toByte())
        byteBuffer.put('I'.code.toByte())
        byteBuffer.put('F'.code.toByte())
        byteBuffer.put('F'.code.toByte())
        byteBuffer.putInt(totalLen)
        byteBuffer.put('W'.code.toByte())
        byteBuffer.put('A'.code.toByte())
        byteBuffer.put('V'.code.toByte())
        byteBuffer.put('E'.code.toByte())

        // fmt chunk
        byteBuffer.put('f'.code.toByte())
        byteBuffer.put('m'.code.toByte())
        byteBuffer.put('t'.code.toByte())
        byteBuffer.put(' '.code.toByte())
        byteBuffer.putInt(16) // Subchunk1Size for PCM
        byteBuffer.putShort(1.toShort()) // AudioFormat 1 = PCM
        byteBuffer.putShort(1.toShort()) // NumChannels = 1 (Mono)
        byteBuffer.putInt(sampleRate) // SampleRate
        byteBuffer.putInt(sampleRate * 2) // ByteRate (SampleRate * NumChannels * BitsPerSample/8)
        byteBuffer.putShort(2.toShort()) // BlockAlign (NumChannels * BitsPerSample/8)
        byteBuffer.putShort(16.toShort()) // BitsPerSample = 16

        // data chunk
        byteBuffer.put('d'.code.toByte())
        byteBuffer.put('a'.code.toByte())
        byteBuffer.put('t'.code.toByte())
        byteBuffer.put('a'.code.toByte())
        byteBuffer.putInt(totalDataLen)

        for (sample in samples) {
            byteBuffer.putShort(sample)
        }

        return byteBuffer.array()
    }
}
