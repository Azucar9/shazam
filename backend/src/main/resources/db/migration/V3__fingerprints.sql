-- =============================================================================
-- SECTION 2 — Fingerprint store: the core of the system
-- =============================================================================

CREATE TABLE song_fingerprints (
    hash          INTEGER      NOT NULL,
    song_id       BIGINT       NOT NULL,
    time_offset   INTEGER      NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
) PARTITION BY HASH (hash);

DO $$
DECLARE
    partition_count CONSTANT INTEGER := 256;
    i INTEGER;
BEGIN
    FOR i IN 0 .. partition_count - 1 LOOP
        EXECUTE format(
            'CREATE TABLE song_fingerprints_p%1$s
                 PARTITION OF song_fingerprints
                 FOR VALUES WITH (MODULUS %2$s, REMAINDER %1$s);',
            i, partition_count
        );
    END LOOP;
END $$;

CREATE INDEX idx_song_fingerprints_hash
    ON song_fingerprints (hash) INCLUDE (song_id, time_offset);

COMMENT ON TABLE song_fingerprints IS
    'Hash-partitioned (256-way) fingerprint store. Not a normal relational '
    'table — treat as a hash index with payload. No surrogate PK by design.';
