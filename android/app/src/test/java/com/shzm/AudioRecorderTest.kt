package com.shzm

import com.shzm.audio.AudioRecorder
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AudioRecorderTest {

    @Test
    fun testWavHeaderFormat() {
        val recorder = AudioRecorder(sampleRate = 11025)

        // Synthesize 1 second of audio at 11025 Hz
        val sampleRate = 11025
        val durationSec = 1
        val samples = ShortArray(sampleRate * durationSec) { index ->
            (Math.sin(2.0 * Math.PI * 440.0 * index / sampleRate) * 10000).toInt().toShort()
        }

        // Use reflection to access private createWavBytes method
        val method = AudioRecorder::class.java.getDeclaredMethod(
            "createWavBytes",
            ShortArray::class.java,
            Int::class.javaPrimitiveType
        )
        method.isAccessible = true

        val wavBytes = method.invoke(recorder, samples, sampleRate) as ByteArray

        // Verify total size = 44 bytes header + (samples.size * 2)
        val expectedDataLen = samples.size * 2
        assertEquals(44 + expectedDataLen, wavBytes.size)

        val buffer = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)

        // 1. RIFF chunk header
        val riff = ByteArray(4)
        buffer.get(riff)
        assertEquals("RIFF", String(riff))

        val totalLen = buffer.getInt()
        assertEquals(36 + expectedDataLen, totalLen)

        val wave = ByteArray(4)
        buffer.get(wave)
        assertEquals("WAVE", String(wave))

        // 2. fmt chunk
        val fmt = ByteArray(4)
        buffer.get(fmt)
        assertEquals("fmt ", String(fmt))

        val subchunk1Size = buffer.getInt()
        assertEquals(16, subchunk1Size)

        val audioFormat = buffer.getShort()
        assertEquals(1.toShort(), audioFormat) // PCM = 1

        val numChannels = buffer.getShort()
        assertEquals(1.toShort(), numChannels) // Mono = 1

        val readSampleRate = buffer.getInt()
        assertEquals(sampleRate, readSampleRate)

        val byteRate = buffer.getInt()
        assertEquals(sampleRate * 2, byteRate)

        val blockAlign = buffer.getShort()
        assertEquals(2.toShort(), blockAlign)

        val bitsPerSample = buffer.getShort()
        assertEquals(16.toShort(), bitsPerSample)

        // 3. data chunk
        val data = ByteArray(4)
        buffer.get(data)
        assertEquals("data", String(data))

        val dataLen = buffer.getInt()
        assertEquals(expectedDataLen, dataLen)

        // First sample check
        val firstSample = buffer.getShort()
        assertEquals(samples[0], firstSample)
    }
}
