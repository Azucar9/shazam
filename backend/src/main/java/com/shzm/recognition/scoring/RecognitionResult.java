package com.shzm.recognition.scoring;

import java.util.List;

public sealed interface RecognitionResult permits RecognitionResult.Matched, RecognitionResult.NoMatch {

    record Matched(
            Long songId,
            double internalMatchScore,
            double userFacingConfidence,
            int dominantBucketMatches,
            int totalMatches,
            double dominanceMargin,
            int offsetDeltaFrames
    ) implements RecognitionResult {}

    record NoMatch(
            String reason,
            List<CandidateScore> candidates
    ) implements RecognitionResult {}
}
