package com.shzm.recognition.scoring;

public record CandidateScore(
        Long songId,
        int dominantBucketDelta,
        int dominantBucketMatches,
        int totalMatches,
        int uniqueQueryOffsets,
        double offsetConsistency,
        double internalMatchScore,
        double userFacingConfidence
) {}
