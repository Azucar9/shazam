-- =============================================================================
-- SECTION 3 — Ingestion jobs
-- =============================================================================

CREATE TABLE ingestion_jobs (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    song_id         BIGINT       NOT NULL REFERENCES songs(id) ON DELETE CASCADE,
    status          TEXT         NOT NULL DEFAULT 'PENDING',
    attempt_count   INTEGER      NOT NULL DEFAULT 0,
    max_attempts    INTEGER      NOT NULL DEFAULT 5,
    last_error      TEXT,
    locked_by       TEXT,
    locked_at       TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_ingestion_jobs_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'RETRYING')),
    CONSTRAINT ck_ingestion_jobs_attempt_count_nonneg
        CHECK (attempt_count >= 0),
    CONSTRAINT ck_ingestion_jobs_max_attempts_positive
        CHECK (max_attempts > 0)
);

CREATE INDEX idx_ingestion_jobs_song_id ON ingestion_jobs (song_id);

CREATE INDEX idx_ingestion_jobs_claimable
    ON ingestion_jobs (created_at)
    WHERE status IN ('PENDING', 'RETRYING');
