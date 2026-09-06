package com.shzm.recognition.scoring;

import com.shzm.fingerprint.domain.FingerprintMatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RecognitionScoringServiceTest {

    private RecognitionScoringService scoringService;
    private ScoringConfig config;

    @BeforeEach
    void setUp() {
        config = ScoringConfig.defaultConfig();
        scoringService = new RecognitionScoringService(config);
    }

    @Test
    @DisplayName("Scenario 1: Same song with consistent time offsets produces high-confidence MATCHED result")
    void testSameSongConsistentOffsets() {
        Long songId = 42L;
        int trueDelta = 100; // Expected offset delta (dbOffset - queryOffset)

        List<FingerprintMatch> matches = new ArrayList<>();
        // Add 25 matches that all align on trueDelta (with small +-1 jitter absorbed by bucket width 2)
        for (int queryOffset = 10; queryOffset <= 34; queryOffset++) {
            int jitter = (queryOffset % 2 == 0) ? 0 : 1;
            matches.add(new FingerprintMatch(songId, queryOffset + trueDelta + jitter, queryOffset));
        }

        // Add 3 random noise collisions for the same song at random offsets
        matches.add(new FingerprintMatch(songId, 500, 10));
        matches.add(new FingerprintMatch(songId, 650, 15));
        matches.add(new FingerprintMatch(songId, 900, 20));

        RecognitionResult result = scoringService.scoreMatches(matches);

        assertInstanceOf(RecognitionResult.Matched.class, result);
        RecognitionResult.Matched matched = (RecognitionResult.Matched) result;

        assertEquals(songId, matched.songId());
        assertTrue(matched.dominantBucketMatches() >= 25);
        assertTrue(matched.internalMatchScore() >= config.minConfidenceThreshold());
        assertTrue(matched.userFacingConfidence() > 0.70);
        assertTrue(matched.dominanceMargin() > config.minDominanceRatio());
    }

    @Test
    @DisplayName("Scenario 2: Different song with randomly scattered offsets produces NO_MATCH")
    void testDifferentSongScatteredOffsets() {
        Long songId = 99L;
        List<FingerprintMatch> matches = new ArrayList<>();

        // 15 random collisions, each with a completely distinct delta (scattered)
        for (int i = 0; i < 15; i++) {
            int queryOffset = i * 5;
            int dbOffset = (i * 73 + 17) % 1000; // scattered pseudo-random offset
            matches.add(new FingerprintMatch(songId, dbOffset, queryOffset));
        }

        RecognitionResult result = scoringService.scoreMatches(matches);

        assertInstanceOf(RecognitionResult.NoMatch.class, result);
        RecognitionResult.NoMatch noMatch = (RecognitionResult.NoMatch) result;
        assertTrue(noMatch.reason().contains("Insufficient offset-consistent matches"));
    }

    @Test
    @DisplayName("Scenario 3: Empty input matches list produces NO_MATCH with zero candidates")
    void testEmptyInputMatches() {
        RecognitionResult result = scoringService.scoreMatches(List.of());

        assertInstanceOf(RecognitionResult.NoMatch.class, result);
        RecognitionResult.NoMatch noMatch = (RecognitionResult.NoMatch) result;
        assertTrue(noMatch.candidates().isEmpty());
    }

    @Test
    @DisplayName("Scenario 4: Two candidates with narrow score margin produces NO_MATCH due to ambiguity")
    void testNarrowMarginTwoCandidates() {
        Long songA = 101L;
        Long songB = 202L;

        List<FingerprintMatch> matches = new ArrayList<>();

        // Candidate A: 10 consistent hits at delta 50
        for (int i = 0; i < 10; i++) {
            matches.add(new FingerprintMatch(songA, 50 + i * 2, i * 2));
        }

        // Candidate B: 9 consistent hits at delta 80
        for (int i = 0; i < 9; i++) {
            matches.add(new FingerprintMatch(songB, 80 + i * 2, i * 2));
        }

        RecognitionResult result = scoringService.scoreMatches(matches);

        // Since Song A and Song B are so close (10 hits vs 9 hits, ratio ~ 1.05 < 1.20), it must return NoMatch
        assertInstanceOf(RecognitionResult.NoMatch.class, result);
        RecognitionResult.NoMatch noMatch = (RecognitionResult.NoMatch) result;
        assertTrue(noMatch.reason().contains("Ambiguous match"));
    }

    @Test
    @DisplayName("Scenario 5: Candidate with insufficient dominant bucket count (< min threshold) produces NO_MATCH")
    void testInsufficientDominantBucketCount() {
        Long songId = 77L;
        List<FingerprintMatch> matches = new ArrayList<>();

        // Only 3 matches (below minDominantBucketMatches=5)
        matches.add(new FingerprintMatch(songId, 100, 0));
        matches.add(new FingerprintMatch(songId, 102, 2));
        matches.add(new FingerprintMatch(songId, 104, 4));

        RecognitionResult result = scoringService.scoreMatches(matches);

        assertInstanceOf(RecognitionResult.NoMatch.class, result);
    }
}
