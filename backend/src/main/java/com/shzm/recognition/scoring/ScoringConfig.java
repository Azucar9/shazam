package com.shzm.recognition.scoring;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "shzm.recognition.scoring")
public record ScoringConfig(
        int offsetBucketWidth,
        int minDominantBucketMatches,
        double minConfidenceThreshold,
        double minDominanceRatio,
        double weightDominantBucket,
        double weightOffsetConsistency,
        double weightUniqueQueryOffsets
) {
    public static ScoringConfig defaultConfig() {
        return new ScoringConfig(
                2,     // 2 frames quantization (~92 ms at 11025 Hz / 512 hop)
                5,     // minimum 5 hits in the dominant bucket to be considered non-coincidental
                0.25,  // minimum internal score threshold
                1.20,  // minimum 20% margin over runner-up
                0.40,  // empirical weight for dominant bucket count
                0.40,  // empirical weight for offset consistency ratio
                0.20   // empirical weight for unique query offset breadth
        );
    }
}
