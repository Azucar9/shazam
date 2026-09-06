package com.shzm.audio.pipeline;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class FingerprintHasher {

    public static final int MIN_DELTA_TIME_FRAMES = 2;   // ~92 ms forward
    public static final int MAX_DELTA_TIME_FRAMES = 50;  // ~2.3 seconds forward
    public static final int TARGET_ZONE_FAN_OUT = 5;     // Up to 5 peak pairs per anchor

    public List<Fingerprint> generateFingerprints(List<SpectralPeak> peaks) {
        List<Fingerprint> fingerprints = new ArrayList<>();
        if (peaks == null || peaks.isEmpty()) {
            return fingerprints;
        }

        int totalPeaks = peaks.size();

        for (int i = 0; i < totalPeaks; i++) {
            SpectralPeak anchor = peaks.get(i);
            int pairedCount = 0;

            for (int j = i + 1; j < totalPeaks && pairedCount < TARGET_ZONE_FAN_OUT; j++) {
                SpectralPeak target = peaks.get(j);
                int deltaT = target.timeFrame() - anchor.timeFrame();

                if (deltaT < MIN_DELTA_TIME_FRAMES) {
                    continue;
                }
                if (deltaT > MAX_DELTA_TIME_FRAMES) {
                    break; // Since peaks are sorted chronologically, subsequent peaks will be even farther
                }

                int hash = packHash(anchor.frequencyBin(), target.frequencyBin(), deltaT);
                fingerprints.add(new Fingerprint(hash, anchor.timeFrame()));
                pairedCount++;
            }
        }

        return fingerprints;
    }

    /**
     * Packs (f1: 10 bits, f2: 10 bits, deltaT: 12 bits) into a 32-bit signed integer.
     */
    public static int packHash(int f1, int f2, int deltaT) {
        return ((f1 & 0x3FF) << 22)
                | ((f2 & 0x3FF) << 12)
                | (deltaT & 0xFFF);
    }
}
