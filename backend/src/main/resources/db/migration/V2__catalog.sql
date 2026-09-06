-- =============================================================================
-- SECTION 1 — Catalog: artists, albums, songs, song_artists
-- =============================================================================

CREATE TABLE artists (
    id            BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id     UUID         NOT NULL DEFAULT gen_random_uuid(),
    name          TEXT         NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_artists_public_id UNIQUE (public_id)
);

CREATE TABLE albums (
    id            BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id     UUID         NOT NULL DEFAULT gen_random_uuid(),
    title         TEXT         NOT NULL,
    artwork_url   TEXT,
    release_date  DATE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_albums_public_id UNIQUE (public_id)
);

CREATE TABLE songs (
    id                  BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id           UUID         NOT NULL DEFAULT gen_random_uuid(),
    title               TEXT         NOT NULL,
    album_id            BIGINT       REFERENCES albums(id),
    duration_ms         INTEGER,
    audio_storage_key   TEXT,
    fingerprint_status  TEXT         NOT NULL DEFAULT 'PENDING',
    fingerprint_count   INTEGER,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_songs_public_id UNIQUE (public_id),
    CONSTRAINT ck_songs_fingerprint_status
        CHECK (fingerprint_status IN ('PENDING', 'PROCESSING', 'READY', 'FAILED')),
    CONSTRAINT ck_songs_duration_positive
        CHECK (duration_ms IS NULL OR duration_ms > 0),
    CONSTRAINT ck_songs_fingerprint_count_nonneg
        CHECK (fingerprint_count IS NULL OR fingerprint_count >= 0)
);

CREATE TABLE song_artists (
    song_id     BIGINT  NOT NULL REFERENCES songs(id)   ON DELETE CASCADE,
    artist_id   BIGINT  NOT NULL REFERENCES artists(id) ON DELETE CASCADE,
    role        TEXT    NOT NULL DEFAULT 'PRIMARY',
    PRIMARY KEY (song_id, artist_id),
    CONSTRAINT ck_song_artists_role CHECK (role IN ('PRIMARY', 'FEATURED'))
);

CREATE INDEX idx_songs_album_id           ON songs (album_id);
CREATE INDEX idx_song_artists_artist_id   ON song_artists (artist_id);

CREATE INDEX idx_songs_fingerprint_status_active
    ON songs (fingerprint_status)
    WHERE fingerprint_status IN ('PENDING', 'PROCESSING', 'FAILED');
