package com.shzm.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RecognitionMetrics {

    private final MeterRegistry meterRegistry;

    private final Timer recognitionLatencyTimer;
    private final DistributionSummary candidateMatchesSummary;

    public RecognitionMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;

        this.recognitionLatencyTimer = Timer.builder("recognition.latency")
                .description("Total time spent servicing audio recognition requests")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        this.candidateMatchesSummary = DistributionSummary.builder("recognition.candidates.count")
                .description("Number of distinct candidate songs evaluated per recognition request")
                .register(meterRegistry);
    }

    public void recordRecognition(String status, Duration duration, int candidateCount) {
        Counter.builder("recognition.requests.total")
                .tag("status", status)
                .description("Total number of recognition requests")
                .register(meterRegistry)
                .increment();

        recognitionLatencyTimer.record(duration);
        candidateMatchesSummary.record(candidateCount);
    }

    public void recordIngestion(String status) {
        Counter.builder("ingestion.jobs.total")
                .tag("status", status)
                .description("Total number of song ingestion jobs processed")
                .register(meterRegistry)
                .increment();
    }
}
