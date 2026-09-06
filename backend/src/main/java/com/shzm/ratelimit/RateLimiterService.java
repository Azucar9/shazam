package com.shzm.ratelimit;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimiterService {

    // In-memory bucket cache (fallback and local instance rate limiter)
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    public boolean tryConsume(String key, int capacity, Duration refillPeriod) {
        Bucket bucket = buckets.computeIfAbsent(key, k -> createNewBucket(capacity, refillPeriod));
        return bucket.tryConsume(1);
    }

    private Bucket createNewBucket(int capacity, Duration refillPeriod) {
        Refill refill = Refill.greedy(capacity, refillPeriod);
        Bandwidth limit = Bandwidth.classic(capacity, refill);
        return Bucket.builder()
                .addLimit(limit)
                .build();
    }
}
