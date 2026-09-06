package com.shzm.audio;

import com.shzm.audio.pipeline.Fingerprint;
import com.shzm.audio.pipeline.FingerprintHasher;
import com.shzm.audio.pipeline.PeakDetector;
import com.shzm.audio.pipeline.SpectrogramBuilder;
import com.shzm.audio.pipeline.SpectralPeak;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class FingerprintEngine {

    private static final Logger log = LoggerFactory.getLogger(FingerprintEngine.class);

    private final SpectrogramBuilder spectrogramBuilder;
    private final PeakDetector peakDetector;
    private final FingerprintHasher fingerprintHasher;

    public FingerprintEngine(SpectrogramBuilder spectrogramBuilder,
                             PeakDetector peakDetector,
                             FingerprintHasher fingerprintHasher) {
        this.spectrogramBuilder = spectrogramBuilder;
        this.peakDetector = peakDetector;
        this.fingerprintHasher = fingerprintHasher;
    }

    public List<Fingerprint> generateFingerprintsFromPcm(short[] pcmSamples) {
        long startTime = System.currentTimeMillis();

        double[][] spectrogram = spectrogramBuilder.buildLogSpectrogram(pcmSamples);
        List<SpectralPeak> peaks = peakDetector.extractPeaks(spectrogram);
        List<Fingerprint> fingerprints = fingerprintHasher.generateFingerprints(peaks);

        long durationMs = System.currentTimeMillis() - startTime;
        log.debug("Fingerprint generation finished in {} ms: {} samples -> {} frames, {} peaks, {} fingerprints",
                durationMs,
                pcmSamples.length,
                spectrogram.length,
                peaks.size(),
                fingerprints.size());

        return fingerprints;
    }
}
