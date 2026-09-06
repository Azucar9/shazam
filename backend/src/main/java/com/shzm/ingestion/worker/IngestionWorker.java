package com.shzm.ingestion.worker;

import com.shzm.audio.AudioDecoder;
import com.shzm.audio.FingerprintEngine;
import com.shzm.audio.pipeline.Fingerprint;
import com.shzm.fingerprint.domain.FingerprintRecord;
import com.shzm.fingerprint.repository.FingerprintRepository;
import com.shzm.ingestion.domain.IngestionJob;
import com.shzm.ingestion.repository.IngestionJobRepository;
import com.shzm.song.domain.FingerprintStatus;
import com.shzm.song.domain.Song;
import com.shzm.song.repository.SongRepository;
import com.shzm.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class IngestionWorker {

    private static final Logger log = LoggerFactory.getLogger(IngestionWorker.class);

    private final IngestionJobRepository jobRepository;
    private final SongRepository songRepository;
    private final FingerprintRepository fingerprintRepository;
    private final StorageService storageService;
    private final AudioDecoder audioDecoder;
    private final FingerprintEngine fingerprintEngine;

    private final String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    @Value("${shzm.ingestion.stale-lock-threshold-minutes:10}")
    private int staleLockThresholdMinutes;

    @Value("${shzm.ingestion.delete-audio-after-completion:false}")
    private boolean deleteAudioAfterCompletion;

    public IngestionWorker(IngestionJobRepository jobRepository,
                           SongRepository songRepository,
                           FingerprintRepository fingerprintRepository,
                           StorageService storageService,
                           AudioDecoder audioDecoder,
                           FingerprintEngine fingerprintEngine) {
        this.jobRepository = jobRepository;
        this.songRepository = songRepository;
        this.fingerprintRepository = fingerprintRepository;
        this.storageService = storageService;
        this.audioDecoder = audioDecoder;
        this.fingerprintEngine = fingerprintEngine;
    }

    @Scheduled(fixedDelayString = "${shzm.ingestion.poll-interval-ms:5000}")
    public void processNextJob() {
        Optional<IngestionJob> claimOpt = jobRepository.claimNextJob();
        if (claimOpt.isEmpty()) {
            return; // Queue is empty
        }

        IngestionJob job = claimOpt.get();
        log.info("[{}] Claimed ingestion job id={} for songId={}", workerId, job.id(), job.songId());

        IngestionJob claimedJob = job.withClaim(workerId);
        jobRepository.save(claimedJob);

        try {
            Song song = songRepository.findById(claimedJob.songId())
                    .orElseThrow(() -> new IllegalStateException("Song not found for job: " + claimedJob.songId()));

            songRepository.save(song.withStatusAndCount(FingerprintStatus.PROCESSING, song.fingerprintCount(), song.durationMs()));

            // 1. Fetch audio from object storage
            long startTime = System.currentTimeMillis();
            short[] pcmSamples;
            try (InputStream audioStream = storageService.get(song.audioStorageKey())) {
                // 2. Decode to normalized 11025 Hz mono PCM
                pcmSamples = audioDecoder.decodeToPcm(audioStream);
            }

            int durationMs = (int) (((long) pcmSamples.length * 1000L) / AudioDecoder.TARGET_SAMPLE_RATE);

            // 3. Generate fingerprints
            List<Fingerprint> fingerprints = fingerprintEngine.generateFingerprintsFromPcm(pcmSamples);

            List<FingerprintRecord> records = new ArrayList<>(fingerprints.size());
            for (Fingerprint fp : fingerprints) {
                records.add(new FingerprintRecord(fp.hash(), song.id(), fp.timeOffset()));
            }

            // 4. Atomically persist fingerprints and update status
            persistSongFingerprints(song, records, durationMs, claimedJob);

            long totalTime = System.currentTimeMillis() - startTime;
            log.info("[{}] Completed ingestion job id={} for song '{}': generated {} fingerprints in {} ms",
                    workerId, claimedJob.id(), song.title(), records.size(), totalTime);

        } catch (Exception ex) {
            log.error("[{}] Error processing ingestion job id={}: {}", workerId, claimedJob.id(), ex.getMessage(), ex);
            handleJobFailure(claimedJob, ex.getMessage());
        }
    }

    @Transactional
    public void persistSongFingerprints(Song song, List<FingerprintRecord> records, int durationMs, IngestionJob job) {
        // Delete previous fingerprints for idempotency
        fingerprintRepository.deleteBySongId(song.id());

        // Batch insert new fingerprints
        fingerprintRepository.batchInsert(records);

        // Mark song READY
        Song readySong = song.withStatusAndCount(FingerprintStatus.READY, records.size(), durationMs);

        // Clean up audio file from storage if configured to save local disk space
        if (deleteAudioAfterCompletion && readySong.audioStorageKey() != null) {
            try {
                storageService.delete(readySong.audioStorageKey());
                readySong = readySong.withAudioStorageKey(null);
                log.info("[{}] Auto-deleted audio file '{}' after successful ingestion", workerId, song.audioStorageKey());
            } catch (Exception ex) {
                log.warn("[{}] Failed to delete audio file after ingestion: {}", workerId, ex.getMessage());
            }
        }

        songRepository.save(readySong);

        // Mark job COMPLETED
        jobRepository.save(job.withCompleted());
    }

    private void handleJobFailure(IngestionJob job, String errorMessage) {
        try {
            IngestionJob failedJob = job.withFailure(errorMessage);
            jobRepository.save(failedJob);

            songRepository.findById(job.songId()).ifPresent(song -> {
                FingerprintStatus status = (failedJob.attemptCount() >= failedJob.maxAttempts()) ?
                        FingerprintStatus.FAILED : FingerprintStatus.PENDING;
                songRepository.save(song.withStatusAndCount(status, song.fingerprintCount(), song.durationMs()));
            });
        } catch (Exception ex) {
            log.error("Failed to record job failure state: {}", ex.getMessage());
        }
    }

    @Scheduled(fixedDelay = 300000) // Every 5 minutes
    public void recoverStaleLocks() {
        Instant cutoff = Instant.now().minus(staleLockThresholdMinutes, ChronoUnit.MINUTES);
        List<IngestionJob> staleJobs = jobRepository.findStaleProcessingJobs(cutoff);

        for (IngestionJob stale : staleJobs) {
            log.warn("Recovering stale ingestion job id={} locked by '{}' at {}",
                    stale.id(), stale.lockedBy(), stale.lockedAt());
            jobRepository.resetStaleJob(stale.id());
        }
    }
}
