package com.shzm.ingestion.repository;

import com.shzm.ingestion.domain.IngestionJob;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface IngestionJobRepository extends CrudRepository<IngestionJob, Long> {

    @Query("""
            SELECT * FROM ingestion_jobs
            WHERE status IN ('PENDING', 'RETRYING')
            ORDER BY created_at ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """)
    Optional<IngestionJob> claimNextJob();

    @Query("SELECT * FROM ingestion_jobs WHERE song_id = :songId ORDER BY id DESC LIMIT 1")
    Optional<IngestionJob> findLatestBySongId(@Param("songId") Long songId);

    @Query("SELECT * FROM ingestion_jobs WHERE status = 'PROCESSING' AND locked_at < :cutoff")
    List<IngestionJob> findStaleProcessingJobs(@Param("cutoff") Instant cutoff);

    @Modifying
    @Query("UPDATE ingestion_jobs SET status = 'RETRYING', locked_by = NULL, locked_at = NULL WHERE id = :id")
    void resetStaleJob(@Param("id") Long id);
}
