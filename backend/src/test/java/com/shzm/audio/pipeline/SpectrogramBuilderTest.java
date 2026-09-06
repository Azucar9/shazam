package com.shzm.audio.pipeline;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpectrogramBuilderTest {

    private SpectrogramBuilder spectrogramBuilder;

    @BeforeEach
    void setUp() {
        spectrogramBuilder = new SpectrogramBuilder();
    }

    @Test
    @DisplayName("Spectrogram dimensions and frequency peak location for 440 Hz pure sine wave")
    void testSineWaveSpectrogram() {
        int sampleRate = 11025;
        double frequency = 440.0; // Musical note A4
        int totalSamples = sampleRate * 2; // 2 seconds of audio = 22,050 samples

        short[] samples = new short[totalSamples];
        for (int i = 0; i < totalSamples; i++) {
            double angle = 2.0 * Math.PI * frequency * i / sampleRate;
            samples[i] = (short) (Math.sin(angle) * 30000.0);
        }

        double[][] spectrogram = spectrogramBuilder.buildLogSpectrogram(samples);

        assertNotNull(spectrogram);
        assertTrue(spectrogram.length > 0);
        assertEquals(SpectrogramBuilder.FREQUENCY_BINS, spectrogram[0].length);

        // Expected bin for 440 Hz:
        // bin = frequency / (sampleRate / windowSize) = 440 / (11025 / 2048) = 440 / 5.3833 ≈ 81.7 -> bin 81 or 82
        int expectedBin = (int) Math.round(frequency / ((double) sampleRate / SpectrogramBuilder.WINDOW_SIZE));

        // In the middle of the audio, the magnitude at expectedBin should dominate over surrounding distant bins
        int middleFrame = spectrogram.length / 2;
        double peakMagnitude = spectrogram[middleFrame][expectedBin];

        double distantLowBinMagnitude = spectrogram[middleFrame][10];  // ~54 Hz
        double distantHighBinMagnitude = spectrogram[middleFrame][500]; // ~2691 Hz

        assertTrue(peakMagnitude > distantLowBinMagnitude + 20.0, "Peak at 440Hz must be >20dB above low frequencies");
        assertTrue(peakMagnitude > distantHighBinMagnitude + 20.0, "Peak at 440Hz must be >20dB above high frequencies");
    }

    @Test
    @DisplayName("Empty or undersized audio returns empty spectrogram")
    void testUndersizedSamples() {
        short[] shortSamples = new short[500]; // Less than WINDOW_SIZE (2048)
        double[][] spectrogram = spectrogramBuilder.buildLogSpectrogram(shortSamples);
        assertEquals(0, spectrogram.length);
    }
}
