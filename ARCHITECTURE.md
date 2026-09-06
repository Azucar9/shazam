# Shzm Architecture & System Design Document

This document provides a comprehensive architectural reference for **Shzm**, an enterprise-grade, highly scalable music recognition application composed of a **Java 21+ Spring Boot backend** and a **native Android application (Kotlin + Jetpack Compose)**.

---

## 1. High-Level Architecture

The system operates as a modular monolith on the backend and a Clean Architecture client on Android.

```
┌────────────────────────────────────────────────────────────────────────┐
│                        Android Client (Kotlin)                         │
│  - Jetpack Compose + Material 3 UI                                     │
│  - AudioRecord: 11,025 Hz Mono 16-bit PCM ambient capture              │
│  - Live Amplitude Visualizer (RMS StateFlow)                           │
│  - Retrofit + OkHttp with Mutex TokenAuthenticator (401 Refresh)      │
│  - Room Database for Offline Recognition History                       │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ HTTP / Multipart POST (WAV audio)
                                    ▼
┌────────────────────────────────────────────────────────────────────────┐
│                      Spring Boot Backend (Java 21)                     │
│                                                                        │
│  ┌───────────────────────┐          ┌───────────────────────────────┐  │
│  │   Tomcat Thread Pool  │          │      RecognitionExecutor      │  │
│  │  (I/O, Auth, Filter)  │ ───────► │ (CPU-bound: FFT & Peak Detect)│  │
│  └───────────────────────┘          └───────────────────────────────┘  │
│             │                                       │                  │
│             ▼                                       ▼                  │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                   Database Layer (PostgreSQL 18+)                │  │
│  │  - 256 Hash Partitions: song_fingerprints_p0 .. p255             │  │
│  │  - Covering Index: (hash) INCLUDE (song_id, time_offset)         │  │
│  │  - Load-Bearing Optimization Fence: OFFSET 0                     │  │
│  │  - Partition Pruning via UNNEST & CROSS JOIN LATERAL             │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│             │                                       │                  │
│             ▼                                       ▼                  │
│  ┌───────────────────────┐          ┌───────────────────────────────┐  │
│  │     Redis 7+ Cache    │          │    Object Storage (MinIO)     │  │
│  │ - Bucket4j Rate Limit │          │ - Master song audio archives  │  │
│  │ - Token Blacklist     │          │ - Album artwork images        │  │
│  └───────────────────────┘          └───────────────────────────────┘  │
└────────────────────────────────────────────────────────────────────────┘
```

---

## 2. Audio Processing Engine

The audio engine processes raw queries and master tracks into robust, noise-invariant combinatorial hashes:

```
Audio Input (WAV, MP3, AAC, FLAC)
  │
  ▼
[AudioDecoder]
  - Decodes via FFmpeg process builder to signed 16-bit PCM, mono, 11,025 Hz
  │
  ▼
[SpectrogramBuilder]
  - Hann Window: 2,048 samples (185.76 ms window), 512 samples hop (46.44 ms step, 75% overlap)
  - Radix-2 Cooley-Tukey FFT: produces 1,024 frequency bins (0 to 5,512.5 Hz)
  - Log-magnitude transform: 20 · log10(magnitude + 1e-9) in decibels
  │
  ▼
[PeakDetector]
  - Divides spectrum into 5 frequency sub-bands:
      Band 0:   0 – 100 Hz   (sub-bass / kick)
      Band 1: 100 – 400 Hz   (bass / low-mid)
      Band 2: 400 – 1000 Hz  (vocal core / mid)
      Band 3: 1000 – 2500 Hz (upper-mid)
      Band 4: 2500 – 5500 Hz (treble / presence)
  - Suppresses points below -60.0 dB noise floor
  - Extracts local maxima using a ±2 frame time window and ±1 bin frequency neighborhood
  │
  ▼
[FingerprintHasher]
  - Combinatorial target zone pairing:
      Anchor peak (f1, t1) pairs with next 5 peaks in forward window [t1 + 2, t1 + 50]
  - Bit-packed 32-bit INTEGER representation:
      Bits [31..22] : Anchor frequency bin (10 bits, 0–1023)
      Bits [21..12] : Target frequency bin (10 bits, 0–1023)
      Bits [11..0]  : Time delta Δt (12 bits, 0–4095 frames)
```

---

## 3. Database Partitioning & Query Execution

### 3.1 256 Hash Partitions
`song_fingerprints` is partitioned across 256 physical tables (`song_fingerprints_p0` through `song_fingerprints_p255`) based on `hash` modulo 256.

### 3.2 Covering Index
Each partition features a covering B-tree index:
```sql
CREATE INDEX idx_song_fingerprints_hash
    ON song_fingerprints (hash)
    INCLUDE (song_id, time_offset);
```
This guarantees an **Index-Only Scan**, completely eliminating table heap fetches.

### 3.3 The Load-Bearing Optimization Fence (`OFFSET 0`)
```sql
SELECT
    sf.song_id,
    sf.time_offset  AS db_time_offset,
    q.query_offset  AS query_time_offset
FROM unnest(?::int[], ?::int[]) AS q(query_hash, query_offset)
CROSS JOIN LATERAL (
    SELECT song_id, time_offset
    FROM song_fingerprints
    WHERE hash = q.query_hash
    OFFSET 0   -- load-bearing optimization fence: forces per-hash partition pruning
) sf;
```
Without `OFFSET 0`, PostgreSQL's cost-based query optimizer attempts to hash-join the unnested array across all 256 partition scans, resulting in catastrophic query times (~135 ms). With `OFFSET 0`, PostgreSQL treats the subquery as an optimization barrier, executing an efficient nested-loop parameterized index seek against only the specific partition containing that hash, reducing query times to **< 2 ms**.

---

## 4. 4-Factor Recognition Scoring Algorithm

Once candidate raw matches `(song_id, db_time_offset, query_time_offset)` are returned, the in-memory `RecognitionScoringService` calculates the time delta:
$$\Delta t = \text{db\_time\_offset} - \text{query\_time\_offset}$$

Deltas are quantized into 2-frame buckets ($\approx 92.88\text{ ms}$). The final score for each candidate is calculated using 4 weighted components:

1. **Dominant Bucket Match Count** ($w_1 = 0.35$):
   $$\text{CountScore} = \min\left(1.0, \frac{\text{dominantCount}}{\text{targetMatches}}\right)$$
2. **Offset Consistency Ratio** ($w_2 = 0.35$):
   $$\text{ConsistencyScore} = \frac{\text{dominantCount}}{\text{totalCandidateMatches}}$$
3. **Unique Query Offset Breadth** ($w_3 = 0.15$):
   $$\text{BreadthScore} = \min\left(1.0, \frac{\text{distinctQueryOffsetsInBucket}}{\text{dominantCount}}\right)$$
4. **Dominance Margin over Runner-Up** ($w_4 = 0.15$):
   $$\text{MarginScore} = \min\left(1.0, \frac{\text{topCount} - \text{secondCount}}{\text{topCount}}\right)$$

Total Composite Confidence:
$$\text{Confidence} = 0.35 \cdot \text{Count} + 0.35 \cdot \text{Consistency} + 0.15 \cdot \text{Breadth} + 0.15 \cdot \text{Margin}$$

Thresholds enforced:
- Minimum dominant matches: $\ge 5$
- Minimum confidence: $\ge 0.60$
- Runner-up dominance ratio: $\ge 1.2\times$

---

## 5. Security & Authentication

- **Argon2id** password hashing (`m=65536, t=3, p=1`).
- **Rotating JWT Access & Refresh Tokens**:
  - Access token lifetime: 15 minutes (HMAC-SHA256).
  - Refresh token lifetime: 7 days.
  - **Token Family Reuse Detection**: Refresh tokens are grouped into UUID families. If a previously consumed or revoked refresh token is presented, the entire family is immediately invalidated, preventing replay attacks.
- **RFC 9457 Problem Details**: Standardized, machine-readable JSON error responses for all 4xx/5xx conditions.
- **Bucket4j Rate Limiting**: Token-bucket algorithm enforcing IP and User request quotas.
