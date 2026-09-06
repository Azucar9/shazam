package com.shzm.recognition.application;

import com.shzm.audio.AudioDecoder;
import com.shzm.audio.AudioValidator;
import com.shzm.audio.FingerprintEngine;
import com.shzm.audio.pipeline.Fingerprint;
import com.shzm.common.exception.AudioTooShortException;
import com.shzm.common.exception.ShzmException;
import com.shzm.fingerprint.domain.FingerprintMatch;
import com.shzm.fingerprint.repository.FingerprintRepository;
import com.shzm.history.domain.RecognitionHistory;
import com.shzm.history.repository.RecognitionHistoryRepository;
import com.shzm.recognition.api.dto.RecognitionResponse;
import com.shzm.recognition.scoring.RecognitionResult;
import com.shzm.recognition.scoring.RecognitionScoringService;
import com.shzm.security.UserPrincipal;
import com.shzm.song.dto.SongDto;
import com.shzm.song.service.SongService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class RecognitionService {

    private static final Logger log = LoggerFactory.getLogger(RecognitionService.class);

    private final AudioValidator audioValidator;
    private final AudioDecoder audioDecoder;
    private final FingerprintEngine fingerprintEngine;
    private final FingerprintRepository fingerprintRepository;
    private final RecognitionScoringService scoringService;
    private final SongService songService;
    private final RecognitionHistoryRepository historyRepository;
    private final com.shzm.observability.RecognitionMetrics metrics;

    private final ExecutorService recognitionExecutor;

    private static final int MIN_SAMPLES_REQUIRED = 3 * AudioDecoder.TARGET_SAMPLE_RATE; // 3 seconds of audio

    public RecognitionService(AudioValidator audioValidator,
                              AudioDecoder audioDecoder,
                              FingerprintEngine fingerprintEngine,
                              FingerprintRepository fingerprintRepository,
                              RecognitionScoringService scoringService,
                              SongService songService,
                              RecognitionHistoryRepository historyRepository,
                              com.shzm.observability.RecognitionMetrics metrics,
                              @Value("${shzm.recognition.executor.core-pool-size:8}") int corePoolSize,
                              @Value("${shzm.recognition.executor.max-pool-size:16}") int maxPoolSize,
                              @Value("${shzm.recognition.executor.queue-capacity:50}") int queueCapacity) {
        this.audioValidator = audioValidator;
        this.audioDecoder = audioDecoder;
        this.fingerprintEngine = fingerprintEngine;
        this.fingerprintRepository = fingerprintRepository;
        this.scoringService = scoringService;
        this.songService = songService;
        this.historyRepository = historyRepository;
        this.metrics = metrics;

        // Bounded thread pool with CallerRunsPolicy backpressure
        this.recognitionExecutor = new ThreadPoolExecutor(
                corePoolSize,
                maxPoolSize,
                60L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueCapacity),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    public RecognitionResponse recognize(InputStream audioInputStream,
                                         long audioSizeBytes,
                                         long maxSizeBytes,
                                         UserPrincipal userPrincipal) {
        UUID recognitionId = UUID.randomUUID();
        long startTime = System.currentTimeMillis();

        // 1. Validate incoming stream format and size
        audioValidator.validateAudioStream(audioInputStream, audioSizeBytes, maxSizeBytes);

        // 2. Offload CPU-heavy audio decoding and FFT fingerprinting to bounded worker pool
        CompletableFuture<List<Fingerprint>> future = CompletableFuture.supplyAsync(() -> {
            short[] pcmSamples = audioDecoder.decodeToPcm(audioInputStream);
            if (pcmSamples.length < MIN_SAMPLES_REQUIRED) {
                throw new AudioTooShortException("Audio snippet must be at least 3 seconds in duration.");
            }
            return fingerprintEngine.generateFingerprintsFromPcm(pcmSamples);
        }, recognitionExecutor);

        List<Fingerprint> queryFingerprints;
        try {
            queryFingerprints = future.get(15, TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException ex) {
            Throwable cause = ex instanceof ExecutionException ? ex.getCause() : ex;
            if (cause instanceof AudioTooShortException shortEx) {
                throw shortEx;
            }
            log.error("Recognition processing error or timeout: {}", cause.getMessage(), cause);
            throw new ShzmException("Failed to process audio for recognition.", cause);
        }

        if (queryFingerprints.isEmpty()) {
            recordHistory(userPrincipal, null, "NO_MATCH", 0.0f);
            return RecognitionResponse.noMatch(recognitionId);
        }

        // 3. Extract parallel arrays for database batch lookup
        int count = queryFingerprints.size();
        Integer[] hashes = new Integer[count];
        Integer[] offsets = new Integer[count];
        for (int i = 0; i < count; i++) {
            Fingerprint fp = queryFingerprints.get(i);
            hashes[i] = fp.hash();
            offsets[i] = fp.timeOffset();
        }

        long dbStart = System.currentTimeMillis();
        List<FingerprintMatch> rawMatches = fingerprintRepository.findMatches(hashes, offsets);
        long dbDuration = System.currentTimeMillis() - dbStart;

        log.debug("Database matched {} raw records in {} ms from {} query hashes.",
                rawMatches.size(), dbDuration, count);

        // 4. Score matches using histogram delta voting
        RecognitionResult result = scoringService.scoreMatches(rawMatches);

        long totalDuration = System.currentTimeMillis() - startTime;
        java.time.Duration reqDuration = java.time.Duration.ofMillis(totalDuration);

        if (result instanceof RecognitionResult.Matched matched) {
            SongDto songDto = songService.getSongDtoById(matched.songId());
            recordHistory(userPrincipal, matched.songId(), "MATCHED", (float) matched.userFacingConfidence());
            metrics.recordRecognition("MATCHED", reqDuration, rawMatches.size());

            log.info("Recognized song '{}' (id={}) with confidence {} in {} ms",
                    songDto.title(), matched.songId(), matched.userFacingConfidence(), totalDuration);

            return RecognitionResponse.matched(recognitionId, songDto, matched.userFacingConfidence());
        } else {
            recordHistory(userPrincipal, null, "NO_MATCH", 0.0f);
            metrics.recordRecognition("NO_MATCH", reqDuration, rawMatches.size());
            log.info("No match found for recognition query in {} ms", totalDuration);
            return RecognitionResponse.noMatch(recognitionId);
        }
    }

    private void recordHistory(UserPrincipal userPrincipal, Long songId, String status, Float confidence) {
        if (userPrincipal != null) {
            try {
                RecognitionHistory history = RecognitionHistory.create(
                        userPrincipal.id(),
                        songId,
                        status,
                        confidence
                );
                historyRepository.save(history);
            } catch (Exception ex) {
                log.warn("Failed to record recognition history: {}", ex.getMessage());
            }
        }
    }
}
