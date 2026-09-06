package com.shzm.audio;

import com.shzm.audio.pipeline.Fingerprint;
import com.shzm.audio.pipeline.FingerprintHasher;
import com.shzm.audio.pipeline.PeakDetector;
import com.shzm.audio.pipeline.SpectrogramBuilder;
import com.shzm.fingerprint.domain.FingerprintMatch;
import com.shzm.recognition.scoring.RecognitionResult;
import com.shzm.recognition.scoring.RecognitionScoringService;
import com.shzm.recognition.scoring.ScoringConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FingerprintEngineEndToEndTest {

    private FingerprintEngine fingerprintEngine;
    private RecognitionScoringService scoringService;

    @BeforeEach
    void setUp() {
        SpectrogramBuilder spectrogramBuilder = new SpectrogramBuilder();
        PeakDetector peakDetector = new PeakDetector();
        FingerprintHasher fingerprintHasher = new FingerprintHasher();
        fingerprintEngine = new FingerprintEngine(spectrogramBuilder, peakDetector, fingerprintHasher);

        scoringService = new RecognitionScoringService(ScoringConfig.defaultConfig());
    }

    @Test
    @DisplayName("End-to-end: Sub-clip of synthetic multitone audio is successfully recognized with high confidence")
    void testEndToEndSubclipRecognition() {
        int sampleRate = AudioDecoder.TARGET_SAMPLE_RATE; // 11025 Hz
        int fullDurationSec = 10;
        int fullSamplesCount = fullDurationSec * sampleRate;

        // Generate synthetic song A with distinct melody chord progression:
        // Chord sequence every 2 seconds:
        // 0-2s: 440 Hz (A4) + 554 Hz (C#5)
        // 2-4s: 494 Hz (B4) + 622 Hz (D#5)
        // 4-6s: 523 Hz (C5) + 659 Hz (E5)
        // 6-8s: 587 Hz (D5) + 740 Hz (F#5)
        // 8-10s: 659 Hz (E5) + 830 Hz (G#5)
        short[] fullSongSamples = createMelodicChordSamples(sampleRate, fullDurationSec);

        // Ingest song into mock DB index
        Long songId = 1001L;
        List<Fingerprint> storedFingerprints = fingerprintEngine.generateFingerprintsFromPcm(fullSongSamples);
        assertFalse(storedFingerprints.isEmpty(), "Full song must generate fingerprints");

        // Create in-memory hash index: hash -> list of (songId, timeOffset)
        Map<Integer, List<int[]>> mockDbIndex = new HashMap<>();
        for (Fingerprint fp : storedFingerprints) {
            mockDbIndex.computeIfAbsent(fp.hash(), k -> new ArrayList<>())
                    .add(new int[]{songId.intValue(), fp.timeOffset()});
        }

        // Query snippet: slice a 4-second sub-clip starting at 3.0 seconds (sample 33075 to 77175)
        int snippetStartSec = 3;
        int snippetDurationSec = 4;
        int snippetStartSample = snippetStartSec * sampleRate;
        int snippetSampleCount = snippetDurationSec * sampleRate;

        short[] querySamples = Arrays.copyOfRange(
                fullSongSamples,
                snippetStartSample,
                snippetStartSample + snippetSampleCount
        );

        // Generate query fingerprints from the ambient snippet
        List<Fingerprint> queryFingerprints = fingerprintEngine.generateFingerprintsFromPcm(querySamples);
        assertFalse(queryFingerprints.isEmpty(), "Query snippet must generate fingerprints");

        // Simulate PostgreSQL recognize_lookup query:
        List<FingerprintMatch> rawMatches = new ArrayList<>();
        for (Fingerprint queryFp : queryFingerprints) {
            List<int[]> dbHits = mockDbIndex.get(queryFp.hash());
            if (dbHits != null) {
                for (int[] hit : dbHits) {
                    rawMatches.add(new FingerprintMatch((long) hit[0], hit[1], queryFp.timeOffset()));
                }
            }
        }

        assertFalse(rawMatches.isEmpty(), "Query must produce raw matching fingerprint rows");

        // Run RecognitionScoringService
        RecognitionResult result = scoringService.scoreMatches(rawMatches);

        // Verify match
        assertInstanceOf(RecognitionResult.Matched.class, result);
        RecognitionResult.Matched matched = (RecognitionResult.Matched) result;

        assertEquals(songId, matched.songId(), "Matched song ID must be exactly the stored song ID");
        assertTrue(matched.userFacingConfidence() > 0.70, "Match confidence should be high (> 0.70)");
        assertTrue(matched.dominantBucketMatches() >= 5, "Dominant bucket count must meet threshold");

        // Expected frame offset:
        // snippet starts at 3 seconds = 3 * 11025 = 33075 samples.
        // In FFT frames (hop=512): expected offset delta = 33075 / 512 ≈ 64.6 -> bucket ~64
        int expectedDeltaFrames = snippetStartSample / SpectrogramBuilder.HOP_SIZE;
        assertEquals(expectedDeltaFrames, matched.offsetDeltaFrames(), 4, "Time offset delta should match snippet start point within +-4 frames");
    }

    @Test
    @DisplayName("End-to-end: Completely different audio returns NO_MATCH against stored song")
    void testDifferentAudioProducesNoMatch() {
        int sampleRate = AudioDecoder.TARGET_SAMPLE_RATE;
        short[] songSamples = createMelodicChordSamples(sampleRate, 8);
        List<Fingerprint> storedFingerprints = fingerprintEngine.generateFingerprintsFromPcm(songSamples);

        Map<Integer, List<int[]>> mockDbIndex = new HashMap<>();
        for (Fingerprint fp : storedFingerprints) {
            mockDbIndex.computeIfAbsent(fp.hash(), k -> new ArrayList<>())
                    .add(new int[]{2002, fp.timeOffset()});
        }

        // Generate completely different frequencies: pure high frequency chirp (3000 Hz, 3500 Hz, 4000 Hz)
        short[] differentSongSamples = new short[4 * sampleRate];
        for (int i = 0; i < differentSongSamples.length; i++) {
            double angle = 2.0 * Math.PI * 3400.0 * i / sampleRate;
            differentSongSamples[i] = (short) (Math.sin(angle) * 20000.0);
        }

        List<Fingerprint> queryFingerprints = fingerprintEngine.generateFingerprintsFromPcm(differentSongSamples);

        List<FingerprintMatch> rawMatches = new ArrayList<>();
        for (Fingerprint queryFp : queryFingerprints) {
            List<int[]> dbHits = mockDbIndex.get(queryFp.hash());
            if (dbHits != null) {
                for (int[] hit : dbHits) {
                    rawMatches.add(new FingerprintMatch((long) hit[0], hit[1], queryFp.timeOffset()));
                }
            }
        }

        RecognitionResult result = scoringService.scoreMatches(rawMatches);
        assertInstanceOf(RecognitionResult.NoMatch.class, result);
    }

    private short[] createMelodicChordSamples(int sampleRate, int durationSec) {
        int totalSamples = durationSec * sampleRate;
        short[] samples = new short[totalSamples];

        double[][] chords = {
                {440.0, 554.37, 659.25},  // A major
                {493.88, 622.25, 739.99}, // B major
                {523.25, 659.25, 783.99}, // C major
                {587.33, 739.99, 880.00}, // D major
                {659.25, 830.61, 987.77}  // E major
        };

        int chordDurationSamples = 2 * sampleRate;

        for (int i = 0; i < totalSamples; i++) {
            int chordIndex = (i / chordDurationSamples) % chords.length;
            double[] currentChord = chords[chordIndex];

            double val = 0.0;
            for (double freq : currentChord) {
                val += Math.sin(2.0 * Math.PI * freq * i / sampleRate);
            }
            val /= currentChord.length; // normalize
            samples[i] = (short) (val * 25000.0);
        }

        return samples;
    }
}
