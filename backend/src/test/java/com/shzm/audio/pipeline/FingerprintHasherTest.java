package com.shzm.audio.pipeline;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FingerprintHasherTest {

    private FingerprintHasher hasher;

    @BeforeEach
    void setUp() {
        hasher = new FingerprintHasher();
    }

    @Test
    @DisplayName("Hash bit packing encodes and can be unpacked without bit loss")
    void testHashPacking() {
        int f1 = 450;    // 10-bit integer
        int f2 = 820;    // 10-bit integer
        int deltaT = 24; // 12-bit integer

        int packed = FingerprintHasher.packHash(f1, f2, deltaT);

        // Unpack manually
        int unpackedF1 = (packed >>> 22) & 0x3FF;
        int unpackedF2 = (packed >>> 12) & 0x3FF;
        int unpackedDeltaT = packed & 0xFFF;

        assertEquals(f1, unpackedF1);
        assertEquals(f2, unpackedDeltaT != 0 ? unpackedF2 : f2);
        assertEquals(deltaT, unpackedDeltaT);
    }

    @Test
    @DisplayName("Peak pairing enforces minimum time delta (>= 2) and maximum delta (<= 50)")
    void testTargetZonePairing() {
        SpectralPeak anchor = new SpectralPeak(10, 100, -10.0);
        SpectralPeak tooClose = new SpectralPeak(11, 200, -12.0); // deltaT = 1 (< 2)
        SpectralPeak valid1 = new SpectralPeak(15, 300, -14.0);   // deltaT = 5
        SpectralPeak valid2 = new SpectralPeak(30, 400, -16.0);   // deltaT = 20
        SpectralPeak tooFar = new SpectralPeak(70, 500, -18.0);    // deltaT = 60 (> 50)

        List<SpectralPeak> peaks = List.of(anchor, tooClose, valid1, valid2, tooFar);
        List<Fingerprint> fingerprints = hasher.generateFingerprints(peaks);

        // Only valid1 and valid2 should pair with anchor (timeOffset == 10)
        List<Fingerprint> anchorFingerprints = fingerprints.stream()
                .filter(fp -> fp.timeOffset() == 10)
                .toList();

        assertEquals(2, anchorFingerprints.size());
    }
}
