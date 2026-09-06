-- =============================================================================
-- SECTION 5 — Recognition history
-- =============================================================================

CREATE TABLE recognition_history (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY,
    public_id       UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id         BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    song_id         BIGINT       REFERENCES songs(id),
    status          TEXT         NOT NULL,
    confidence      REAL,
    recognized_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_recognition_history_status
        CHECK (status IN ('MATCHED', 'NO_MATCH', 'ERROR')),
    CONSTRAINT ck_recognition_history_confidence_range
        CHECK (confidence IS NULL OR (confidence >= 0 AND confidence <= 1)),
    PRIMARY KEY (id, recognized_at)
) PARTITION BY RANGE (recognized_at);

ALTER TABLE recognition_history
    ADD CONSTRAINT uq_recognition_history_public_id UNIQUE (public_id, recognized_at);

CREATE INDEX idx_recognition_history_user_recent
    ON recognition_history (user_id, recognized_at DESC);

DO $$
DECLARE
    start_month DATE := date_trunc('month', now())::DATE;
    i INTEGER;
    partition_start DATE;
    partition_end   DATE;
    partition_name  TEXT;
BEGIN
    FOR i IN 0 .. 3 LOOP
        partition_start := (start_month + (i || ' months')::INTERVAL)::DATE;
        partition_end   := (start_month + ((i + 1) || ' months')::INTERVAL)::DATE;
        partition_name  := 'recognition_history_' || to_char(partition_start, 'YYYY_MM');

        EXECUTE format(
            'CREATE TABLE %I PARTITION OF recognition_history
                 FOR VALUES FROM (%L) TO (%L);',
            partition_name, partition_start, partition_end
        );
    END LOOP;
END $$;

-- =============================================================================
-- SECTION 6 — Partition maintenance function
-- =============================================================================

CREATE OR REPLACE FUNCTION ensure_recognition_history_partitions(
    months_ahead INTEGER DEFAULT 3
) RETURNS VOID AS $$
DECLARE
    start_month DATE := date_trunc('month', now())::DATE;
    i INTEGER;
    partition_start DATE;
    partition_end   DATE;
    partition_name  TEXT;
BEGIN
    FOR i IN 0 .. months_ahead LOOP
        partition_start := (start_month + (i || ' months')::INTERVAL)::DATE;
        partition_end   := (start_month + ((i + 1) || ' months')::INTERVAL)::DATE;
        partition_name  := 'recognition_history_' || to_char(partition_start, 'YYYY_MM');

        IF NOT EXISTS (
            SELECT 1 FROM pg_class WHERE relname = partition_name
        ) THEN
            EXECUTE format(
                'CREATE TABLE %I PARTITION OF recognition_history
                     FOR VALUES FROM (%L) TO (%L);',
                partition_name, partition_start, partition_end
            );
        END IF;
    END LOOP;
END;
$$ LANGUAGE plpgsql;
