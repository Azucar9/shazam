package com.shzm.recognition.scoring;

import com.shzm.fingerprint.domain.FingerprintMatch;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RecognitionScoringService {

    private static final Logger log = LoggerFactory.getLogger(RecognitionScoringService.class);

    private final ScoringConfig config;

    public RecognitionScoringService(ScoringConfig config) {
        this.config = config;
    }

    /**
     * Scores and ranks candidate songs based on raw fingerprint matches.
     *
     * @param matches List of unaggregated (songId, dbTimeOffset, queryTimeOffset) matches
     * @return RecognitionResult containing either a confirmed Matched record or an explicit NoMatch
     */
    public RecognitionResult scoreMatches(List<FingerprintMatch> matches) {
        if (matches == null || matches.isEmpty()) {
            log.debug("Recognition query yielded 0 raw fingerprint matches.");
            return new RecognitionResult.NoMatch("No fingerprint matches found.", List.of());
        }

        // Step 1: Group raw matches by song_id
        Map<Long, List<FingerprintMatch>> matchesBySong = new HashMap<>();
        for (FingerprintMatch match : matches) {
            matchesBySong.computeIfAbsent(match.songId(), k -> new ArrayList<>()).add(match);
        }

        log.debug("Grouping produced {} distinct candidate songs from {} raw matches.",
                matchesBySong.size(), matches.size());

        // Step 2: Score each candidate song via time-offset delta histogram voting
        List<CandidateScore> candidateScores = new ArrayList<>();
        for (Map.Entry<Long, List<FingerprintMatch>> entry : matchesBySong.entrySet()) {
            Long songId = entry.getKey();
            List<FingerprintMatch> songMatches = entry.getValue();

            CandidateScore score = evaluateCandidate(songId, songMatches);
            candidateScores.add(score);
        }

        // Step 3: Sort candidates descending by internal match score
        candidateScores.sort(Comparator.comparingDouble(CandidateScore::internalMatchScore).reversed());

        if (candidateScores.isEmpty()) {
            return new RecognitionResult.NoMatch("No valid candidates evaluated.", List.of());
        }

        CandidateScore topCandidate = candidateScores.get(0);

        // Step 4: Validate minimum absolute evidence in dominant offset bucket
        if (topCandidate.dominantBucketMatches() < config.minDominantBucketMatches()) {
            log.debug("Top candidate (songId={}) rejected: dominant bucket matches ({}) < threshold ({})",
                    topCandidate.songId(), topCandidate.dominantBucketMatches(), config.minDominantBucketMatches());
            return new RecognitionResult.NoMatch("Insufficient offset-consistent matches.", candidateScores);
        }

        // Step 5: Check minimum internal confidence score
        if (topCandidate.internalMatchScore() < config.minConfidenceThreshold()) {
            log.debug("Top candidate (songId={}) rejected: internal score ({}) < threshold ({})",
                    topCandidate.songId(), topCandidate.internalMatchScore(), config.minConfidenceThreshold());
            return new RecognitionResult.NoMatch("Confidence score below recognition threshold.", candidateScores);
        }

        // Step 6: Evaluate candidate dominance over runner-up
        double dominanceMargin;
        if (candidateScores.size() > 1) {
            CandidateScore runnerUp = candidateScores.get(1);
            if (runnerUp.internalMatchScore() > 0.0) {
                dominanceMargin = topCandidate.internalMatchScore() / runnerUp.internalMatchScore();
            } else {
                dominanceMargin = Double.POSITIVE_INFINITY;
            }

            if (dominanceMargin < config.minDominanceRatio()) {
                log.debug("Ambiguous match: top candidate score ({}) vs runner-up score ({}), ratio ({}) < threshold ({})",
                        topCandidate.internalMatchScore(), runnerUp.internalMatchScore(),
                        dominanceMargin, config.minDominanceRatio());
                return new RecognitionResult.NoMatch("Ambiguous match: runner-up too close in score.", candidateScores);
            }
        } else {
            dominanceMargin = Double.POSITIVE_INFINITY;
        }

        log.debug("Match confirmed for songId={}: dominantBucket={}, totalMatches={}, consistency={}, internalScore={}, margin={}",
                topCandidate.songId(),
                topCandidate.dominantBucketMatches(),
                topCandidate.totalMatches(),
                topCandidate.offsetConsistency(),
                topCandidate.internalMatchScore(),
                dominanceMargin);

        return new RecognitionResult.Matched(
                topCandidate.songId(),
                topCandidate.internalMatchScore(),
                topCandidate.userFacingConfidence(),
                topCandidate.dominantBucketMatches(),
                topCandidate.totalMatches(),
                dominanceMargin,
                topCandidate.dominantBucketDelta()
        );
    }

    private CandidateScore evaluateCandidate(Long songId, List<FingerprintMatch> matches) {
        int bucketWidth = Math.max(1, config.offsetBucketWidth());

        // Delta histogram: delta -> hit count
        Map<Integer, Integer> histogram = new HashMap<>();
        Set<Integer> uniqueQueryOffsets = new HashSet<>();

        for (FingerprintMatch match : matches) {
            int delta = match.dbTimeOffset() - match.queryTimeOffset();
            // Quantize delta into offset buckets to absorb frame boundary jitter
            int bucket = Math.floorDiv(delta, bucketWidth) * bucketWidth;

            histogram.put(bucket, histogram.getOrDefault(bucket, 0) + 1);
            uniqueQueryOffsets.add(match.queryTimeOffset());
        }

        // Find dominant offset bucket
        int dominantBucket = 0;
        int dominantCount = 0;
        for (Map.Entry<Integer, Integer> bucketEntry : histogram.entrySet()) {
            if (bucketEntry.getValue() > dominantCount) {
                dominantCount = bucketEntry.getValue();
                dominantBucket = bucketEntry.getKey();
            }
        }

        int totalMatches = matches.size();
        double offsetConsistency = (double) dominantCount / (double) totalMatches;
        int uniqueQueryOffsetCount = uniqueQueryOffsets.size();

        /*
         * Empirical scoring function weights:
         * - weightDominantBucket: raw evidence count scaled logarithmically (Math.log1p)
         * - weightOffsetConsistency: proportion of hits agreeing on the dominant alignment [0.0..1.0]
         * - weightUniqueQueryOffsets: breadth of distinct query locations hitting this candidate
         *
         * NOTE: These weights represent reasonable starting constants and must be empirically
         * tuned and benchmarked against realistic ambient noise recordings in production.
         */
        double termDominant = config.weightDominantBucket() * Math.log1p(dominantCount);
        double termConsistency = config.weightOffsetConsistency() * offsetConsistency;
        double termBreadth = config.weightUniqueQueryOffsets() * Math.log1p(uniqueQueryOffsetCount);

        double internalScore = termDominant + termConsistency + termBreadth;

        // User-facing confidence: normalized via sigmoid to [0.0, 1.0] range
        double userFacingConfidence = 1.0 / (1.0 + Math.exp(-2.0 * (internalScore - 1.5)));
        userFacingConfidence = Math.max(0.0, Math.min(0.99, userFacingConfidence));

        return new CandidateScore(
                songId,
                dominantBucket,
                dominantCount,
                totalMatches,
                uniqueQueryOffsetCount,
                offsetConsistency,
                internalScore,
                userFacingConfidence
        );
    }
}
