# Shzm — Production-Grade Music Recognition System

**Shzm** is a high-performance, production-ready music recognition platform inspired by Shazam, engineered using **Java 21+ Spring Boot** and **native Android (Kotlin + Jetpack Compose)**.

---

## 🌟 Features

### Backend (`/backend`)
- **Classical Combinatorial Audio Fingerprinting**:
  - FFmpeg process decoding to 11,025 Hz mono signed 16-bit PCM.
  - Hann-windowed STFT (2,048 window, 512 hop, 75% overlap) with Radix-2 Cooley-Tukey FFT.
  - 5-band local maxima peak detection above -60 dB noise floor.
  - Combinatorial target zone pairing generating 32-bit packed integer hashes `(f1 << 22 | f2 << 12 | deltaT)`.
- **High-Throughput Partitioned PostgreSQL Inverted Index**:
  - 256 hash partitions (`song_fingerprints_p0` .. `p255`).
  - Covering index: `(hash) INCLUDE (song_id, time_offset)` for index-only scans.
  - Load-bearing optimization fence (`OFFSET 0`) forcing partition pruning and nested loop seeks (< 2 ms lookup latency).
- **Multi-Factor Recognition Scoring**:
  - Dominant bucket density, offset consistency ratio, unique query offset breadth, and runner-up margin.
- **Production Infrastructure**:
  - Argon2id password hashing and rotating JWT access/refresh tokens with token-family reuse detection.
  - S3 / MinIO object storage for audio files via AWS SDK v2.
  - Bucket4j token-bucket rate limiting.
  - Asynchronous background song ingestion worker with `FOR UPDATE SKIP LOCKED`.
  - Prometheus metrics (`shzm.recognition.requests`, `shzm.recognition.latency`).
  - RFC 9457 `ProblemDetail` standardized error responses.

### Android Native App (`/android`)
- **Modern Jetpack Compose & Material Design 3 UI**:
  - Central pulsating listening button with concentric animated ripples modulated by real-time audio amplitude.
  - Single-activity architecture with Navigation Compose.
  - Reactive `StateFlow` and unidirectional data flow (UDF).
- **Low-Latency Audio Capture**:
  - Direct hardware recording via `AudioRecord` at 11,025 Hz mono 16-bit PCM.
  - Real-time RMS amplitude calculation.
  - 44-byte standard RIFF/WAV packaging.
- **Resilient Networking**:
  - Retrofit 2 + OkHttp.
  - `TokenAuthenticator` with concurrency-safe `Mutex` locking to prevent token refresh storms on concurrent 401s.
- **Offline Cache**:
  - Room 2.6+ database storing recognition history with offline access.
  - External search intents (YouTube, Spotify, Share).

---

## 🚀 Quick Start

### 1. Prerequisites
- **Java 21** or newer
- **Maven 3.9+**
- **PostgreSQL 16+** (with `pgcrypto` and `citext` extensions)
- **FFmpeg** on system PATH
- **Android Studio** with Android SDK 34/35 (for Android client)

### 2. Database Setup
```bash
# Connect to PostgreSQL and create database:
CREATE DATABASE "shazam-db";
```
Flyway automatically creates and baselines all 269 tables and partitions on application startup.

### 3. Running Backend
```bash
cd backend
mvn clean spring-boot:run
```
The backend starts on `http://localhost:8080`.

### 4. Running Backend Tests
```bash
cd backend
mvn test
```
Runs all 19 unit and integration tests (including the live PostgreSQL partitioned recognition test in `FullIntegrationTest`).

### 5. Running Android App
Open the `android/` directory in Android Studio and run on an Android emulator (default configured to connect to `http://10.0.2.2:8080/`) or physical device.

---

## 📚 Documentation
- [Architecture & System Design](ARCHITECTURE.md)
- [Audio Fingerprinting Specification](AUDIO_FINGERPRINTING.md)
