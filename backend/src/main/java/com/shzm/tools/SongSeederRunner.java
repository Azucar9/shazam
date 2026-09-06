package com.shzm.tools;

import com.shzm.artist.domain.Artist;
import com.shzm.artist.repository.ArtistRepository;
import com.shzm.audio.AudioDecoder;
import com.shzm.audio.FingerprintEngine;
import com.shzm.audio.pipeline.Fingerprint;
import com.shzm.fingerprint.domain.FingerprintRecord;
import com.shzm.fingerprint.repository.FingerprintRepository;
import com.shzm.song.domain.FingerprintStatus;
import com.shzm.song.domain.Song;
import com.shzm.song.repository.SongArtistRepository;
import com.shzm.song.repository.SongRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Component
public class SongSeederRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SongSeederRunner.class);

    private final SongRepository songRepository;
    private final ArtistRepository artistRepository;
    private final SongArtistRepository songArtistRepository;
    private final FingerprintRepository fingerprintRepository;
    private final FingerprintEngine fingerprintEngine;
    private final AudioDecoder audioDecoder;

    public SongSeederRunner(SongRepository songRepository,
                            ArtistRepository artistRepository,
                            SongArtistRepository songArtistRepository,
                            FingerprintRepository fingerprintRepository,
                            FingerprintEngine fingerprintEngine,
                            AudioDecoder audioDecoder) {
        this.songRepository = songRepository;
        this.artistRepository = artistRepository;
        this.songArtistRepository = songArtistRepository;
        this.fingerprintRepository = fingerprintRepository;
        this.fingerprintEngine = fingerprintEngine;
        this.audioDecoder = audioDecoder;
    }

    @Override
    public void run(String... args) {
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.startsWith("--seed=")) {
                String pathStr = arg.substring("--seed=".length()).trim();
                // Strip surrounding quotes if present
                if ((pathStr.startsWith("\"") && pathStr.endsWith("\"")) ||
                    (pathStr.startsWith("'") && pathStr.endsWith("'"))) {
                    pathStr = pathStr.substring(1, pathStr.length() - 1);
                }
                // If the path doesn't exist and there are subsequent tokens without '--', rejoin them
                while (!Files.exists(Paths.get(pathStr)) && i + 1 < args.length && !args[i + 1].startsWith("--")) {
                    pathStr = pathStr + " " + args[++i];
                    if ((pathStr.startsWith("\"") && pathStr.endsWith("\"")) ||
                        (pathStr.startsWith("'") && pathStr.endsWith("'"))) {
                        pathStr = pathStr.substring(1, pathStr.length() - 1);
                    }
                }
                seedFromPath(pathStr);
            } else if (arg.equals("--seed-synthetic")) {
                seedSyntheticDemoSongs();
            }
        }
    }

    public void seedFromPath(String pathStr) {
        Path path = Paths.get(pathStr).toAbsolutePath().normalize();
        if (!Files.exists(path)) {
            System.err.println("[SHZM SEEDER ERROR] Specified path does not exist: " + path);
            return;
        }

        if (Files.isDirectory(path)) {
            System.out.println("[SHZM SEEDER] Scanning directory for audio files: " + path);
            try (Stream<Path> stream = Files.walk(path, 1)) {
                stream.filter(Files::isRegularFile)
                        .filter(this::isAudioFile)
                        .forEach(this::ingestAudioFile);
            } catch (IOException e) {
                System.err.println("[SHZM SEEDER ERROR] Failed to walk directory: " + e.getMessage());
            }
        } else if (isAudioFile(path)) {
            ingestAudioFile(path);
        } else {
            System.err.println("[SHZM SEEDER ERROR] Not a supported audio file (mp3, wav, flac, m4a, aac, ogg): " + path);
        }
    }

    private boolean isAudioFile(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        return name.endsWith(".mp3") || name.endsWith(".wav") || name.endsWith(".m4a")
                || name.endsWith(".flac") || name.endsWith(".aac") || name.endsWith(".ogg");
    }

    public void ingestAudioFile(Path file) {
        String fileName = file.getFileName().toString();
        System.out.println("\n------------------------------------------------------------");
        System.out.println("[SHZM SEEDER] Ingesting: " + fileName);

        // Parse artist and title from filename convention: "Artist - Title.ext" or fallback
        String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
        String parsedArtist = "Unknown Artist";
        String parsedTitle = baseName;

        if (baseName.contains(" - ")) {
            String[] parts = baseName.split(" - ", 2);
            parsedArtist = parts[0].trim();
            parsedTitle = parts[1].trim();
        }

        final String artistName = parsedArtist;
        final String songTitle = parsedTitle;

        try (InputStream inputStream = new BufferedInputStream(Files.newInputStream(file))) {
            long startTime = System.currentTimeMillis();

            // 1. Decode to 11,025 Hz mono PCM via FFmpeg
            System.out.println("[SHZM SEEDER] Decoding audio via FFmpeg to 11,025 Hz mono PCM...");
            short[] pcmSamples = audioDecoder.decodeToPcm(inputStream);
            int durationMs = (int) (((long) pcmSamples.length * 1000L) / AudioDecoder.TARGET_SAMPLE_RATE);

            // 2. Generate fingerprints
            System.out.println("[SHZM SEEDER] Computing STFT spectrogram & combinatorial fingerprints...");
            List<Fingerprint> fingerprints = fingerprintEngine.generateFingerprintsFromPcm(pcmSamples);

            if (fingerprints.isEmpty()) {
                System.err.println("[SHZM SEEDER WARNING] No audio peaks detected. File might be silent.");
                return;
            }

            // 3. Resolve Artist
            Artist artist = artistRepository.findByNameIgnoreCase(artistName)
                    .orElseGet(() -> artistRepository.save(Artist.create(artistName)));

            // 4. Create & save Song record
            Song song = Song.create(songTitle, null, durationMs, file.toString());
            Song savedSong = songRepository.save(song);

            // 5. Link Artist
            songArtistRepository.linkSongArtist(savedSong.id(), artist.id(), "PRIMARY");

            // 6. Batch-insert into 256-partition PostgreSQL table
            System.out.printf("[SHZM SEEDER] Batch inserting %d fingerprints into PostgreSQL partitions...\n", fingerprints.size());
            List<FingerprintRecord> records = new ArrayList<>(fingerprints.size());
            for (Fingerprint fp : fingerprints) {
                records.add(new FingerprintRecord(fp.hash(), savedSong.id(), fp.timeOffset()));
            }

            fingerprintRepository.batchInsert(records);

            // 7. Mark READY
            songRepository.save(savedSong.withStatusAndCount(FingerprintStatus.READY, records.size(), durationMs));

            long totalTime = System.currentTimeMillis() - startTime;
            System.out.println("============================================================");
            System.out.println("  SUCCESSFULLY INGESTED TRACK");
            System.out.println("  Database ID:      " + savedSong.id());
            System.out.println("  Public UUID:      " + savedSong.publicId());
            System.out.println("  Title:            " + songTitle);
            System.out.println("  Artist:           " + artistName);
            System.out.println("  Duration:         " + formatDuration(durationMs));
            System.out.println("  Fingerprints:     " + records.size() + " hashes");
            System.out.println("  Elapsed Time:     " + totalTime + " ms");
            System.out.println("============================================================");

        } catch (Exception e) {
            System.err.println("[SHZM SEEDER ERROR] Ingestion failed for " + fileName + ": " + e.getMessage());
            log.error("Failed to ingest audio file: {}", file, e);
        }
    }

    public void seedSyntheticDemoSongs() {
        System.out.println("\n[SHZM SEEDER] Seeding 3 synthetic demo songs with distinct musical progressions...");

        seedSyntheticSong("Acoustic Sunrise", "Aurora Melody", new double[][]{
                {261.63, 329.63, 392.00}, // C major
                {220.00, 261.63, 329.63}, // A minor
                {174.61, 220.00, 261.63}, // F major
                {196.00, 246.94, 293.66}  // G major
        }, 15);

        seedSyntheticSong("Midnight Neon Drive", "Cyber Wave", new double[][]{
                {146.83, 174.61, 220.00}, // D minor
                {130.81, 164.81, 196.00}, // C major
                {116.54, 146.83, 174.61}, // Bb major
                {130.81, 164.81, 196.00}  // C major
        }, 15);

        seedSyntheticSong("Electric Echoes", "Volt Harmonic", new double[][]{
                {329.63, 392.00, 493.88}, // E minor
                {261.63, 329.63, 392.00}, // C major
                {196.00, 246.94, 293.66}, // G major
                {146.83, 220.00, 293.66}  // D major
        }, 15);

        System.out.println("[SHZM SEEDER] Synthetic demo seeding completed successfully!");
    }

    private void seedSyntheticSong(String title, String artistName, double[][] chords, int durationSec) {
        int sampleRate = AudioDecoder.TARGET_SAMPLE_RATE;
        int totalSamples = durationSec * sampleRate;
        short[] samples = new short[totalSamples];

        int chordDuration = 2 * sampleRate;
        for (int i = 0; i < totalSamples; i++) {
            int chordIdx = (i / chordDuration) % chords.length;
            double[] chord = chords[chordIdx];
            double val = 0.0;
            for (double freq : chord) {
                val += Math.sin(2.0 * Math.PI * freq * i / sampleRate);
            }
            samples[i] = (short) ((val / chord.length) * 25000.0);
        }

        List<Fingerprint> fingerprints = fingerprintEngine.generateFingerprintsFromPcm(samples);
        if (fingerprints.isEmpty()) return;

        Artist artist = artistRepository.findByNameIgnoreCase(artistName)
                .orElseGet(() -> artistRepository.save(Artist.create(artistName)));

        int durationMs = durationSec * 1000;
        Song song = Song.create(title, null, durationMs, "synthetic/" + title);
        Song savedSong = songRepository.save(song);

        songArtistRepository.linkSongArtist(savedSong.id(), artist.id(), "PRIMARY");

        List<FingerprintRecord> records = new ArrayList<>(fingerprints.size());
        for (Fingerprint fp : fingerprints) {
            records.add(new FingerprintRecord(fp.hash(), savedSong.id(), fp.timeOffset()));
        }

        fingerprintRepository.batchInsert(records);
        songRepository.save(savedSong.withStatusAndCount(FingerprintStatus.READY, records.size(), durationMs));

        System.out.printf("  ✓ Ingested '%s' by %s (%d fingerprints, %ds duration)\n",
                title, artistName, records.size(), durationSec);
    }

    private String formatDuration(int durationMs) {
        int seconds = (durationMs / 1000) % 60;
        int minutes = (durationMs / (1000 * 60));
        return String.format("%d:%02d (%d ms)", minutes, seconds, durationMs);
    }
}
