package com.shzm.audio.pipeline;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PeakDetectorTest {

    private PeakDetector peakDetector;

    @BeforeEach
    void setUp() {
        peakDetector = new PeakDetector();
    }

    @Test
    @DisplayName("Local maxima extraction correctly locates synthetic peaks above noise threshold")
    void testPeakDetectionOnSyntheticSpectrogram() {
        int totalFrames = 20;
        int totalBins = 1024;
        double[][] spectrogram = new double[totalFrames][totalBins];

        // Fill background with -70 dB (below -60 dB noise threshold)
        for (int t = 0; t < totalFrames; t++) {
            for (int f = 0; f < totalBins; f++) {
                spectrogram[t][f] = -70.0;
            }
        }

        // Injected prominent peak at t=10, f=100 (in Band 1: 56..185) with magnitude -10 dB
        spectrogram[10][100] = -10.0;

        // Injected prominent peak at t=10, f=250 (in Band 2: 186..371) with magnitude -15 dB
        spectrogram[10][250] = -15.0;

        List<SpectralPeak> peaks = peakDetector.extractPeaks(spectrogram);

        assertFalse(peaks.isEmpty());
        boolean foundPeak1 = peaks.stream().anyMatch(p -> p.timeFrame() == 10 && p.frequencyBin() == 100);
        boolean foundPeak2 = peaks.stream().anyMatch(p -> p.timeFrame() == 10 && p.frequencyBin() == 250);

        assertTrue(foundPeak1, "Injected peak at (10, 100) must be detected");
        assertTrue(foundPeak2, "Injected peak at (10, 250) must be detected");
    }

    @Test
    @DisplayName("Noise below -60 dB produces no peaks")
    void testNoiseSuppression() {
        double[][] spectrogram = new double[10][1024];
        for (int t = 0; t < 10; t++) {
            for (int f = 0; f < 1024; f++) {
                spectrogram[t][f] = -65.0; // all below noise floor
            }
        }

        List<SpectralPeak> peaks = peakDetector.extractPeaks(spectrogram);
        assertTrue(peaks.isEmpty(), "Points below -60dB noise floor should be discarded");
    }
}
