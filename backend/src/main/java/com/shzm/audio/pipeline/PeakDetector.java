package com.shzm.audio.pipeline;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class PeakDetector {

    private static final int TIME_DELTA = 3;       // ±3 frames (approx 138ms neighbourhood)
    private static final int FREQ_DELTA = 4;       // ±4 frequency bins (approx 21.5 Hz neighbourhood)
    private static final double MIN_DB_THRESHOLD = -60.0; // Filter out low-energy noise

    // Frequency band boundaries (bin indices for 11025 Hz / 2048 FFT -> ~5.38 Hz per bin)
    // Band 0: 0 - 300 Hz (bins 0..55)
    // Band 1: 300 - 1000 Hz (bins 56..185)
    // Band 2: 1000 - 2000 Hz (bins 186..371)
    // Band 3: 2000 - 3500 Hz (bins 372..650)
    // Band 4: 3500 - 5512 Hz (bins 651..1023)
    private static final int[][] FREQ_BANDS = {
            {0, 55},
            {56, 185},
            {186, 371},
            {372, 650},
            {651, 1023}
    };
    private static final int MAX_PEAKS_PER_BAND = 2;

    public List<SpectralPeak> extractPeaks(double[][] spectrogram) {
        List<SpectralPeak> peaks = new ArrayList<>();
        if (spectrogram == null || spectrogram.length == 0) {
            return peaks;
        }

        int totalFrames = spectrogram.length;
        int totalBins = spectrogram[0].length;

        for (int t = 0; t < totalFrames; t++) {
            // For this frame, evaluate peaks per frequency band
            for (int[] band : FREQ_BANDS) {
                int bandStart = band[0];
                int bandEnd = Math.min(band[1], totalBins - 1);

                List<SpectralPeak> bandCandidates = new ArrayList<>();

                for (int f = bandStart; f <= bandEnd; f++) {
                    double currentVal = spectrogram[t][f];

                    if (currentVal < MIN_DB_THRESHOLD) {
                        continue;
                    }

                    if (isLocalMaximum(spectrogram, t, f, totalFrames, totalBins, currentVal)) {
                        bandCandidates.add(new SpectralPeak(t, f, currentVal));
                    }
                }

                // Keep only top MAX_PEAKS_PER_BAND by magnitude in this band
                if (bandCandidates.size() > MAX_PEAKS_PER_BAND) {
                    bandCandidates.sort(Comparator.comparingDouble(SpectralPeak::magnitude).reversed());
                    for (int i = 0; i < MAX_PEAKS_PER_BAND; i++) {
                        peaks.add(bandCandidates.get(i));
                    }
                } else {
                    peaks.addAll(bandCandidates);
                }
            }
        }

        // Sort constellation peaks chronologically by time frame
        peaks.sort(Comparator.comparingInt(SpectralPeak::timeFrame)
                .thenComparingInt(SpectralPeak::frequencyBin));

        return peaks;
    }

    private boolean isLocalMaximum(double[][] spectrogram, int t, int f, int totalFrames, int totalBins, double currentVal) {
        int tMin = Math.max(0, t - TIME_DELTA);
        int tMax = Math.min(totalFrames - 1, t + TIME_DELTA);
        int fMin = Math.max(0, f - FREQ_DELTA);
        int fMax = Math.min(totalBins - 1, f + FREQ_DELTA);

        for (int nt = tMin; nt <= tMax; nt++) {
            for (int nf = fMin; nf <= fMax; nf++) {
                if (nt == t && nf == f) {
                    continue;
                }
                if (spectrogram[nt][nf] >= currentVal) {
                    return false; // Found a strictly equal or larger neighbour
                }
            }
        }
        return true;
    }
}
