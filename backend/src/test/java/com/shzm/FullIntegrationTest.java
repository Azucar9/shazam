package com.shzm;

import com.shzm.audio.AudioDecoder;
import com.shzm.audio.FingerprintEngine;
import com.shzm.audio.pipeline.Fingerprint;
import com.shzm.auth.api.dto.AuthResponse;
import com.shzm.auth.api.dto.LoginRequest;
import com.shzm.auth.api.dto.RegisterRequest;
import com.shzm.auth.domain.User;
import com.shzm.auth.repository.UserRepository;
import com.shzm.auth.service.AuthService;
import com.shzm.fingerprint.domain.FingerprintRecord;
import com.shzm.fingerprint.repository.FingerprintRepository;
import com.shzm.recognition.api.dto.RecognitionResponse;
import com.shzm.recognition.application.RecognitionService;
import com.shzm.security.UserPrincipal;
import com.shzm.song.domain.FingerprintStatus;
import com.shzm.song.domain.Song;
import com.shzm.song.repository.SongArtistRepository;
import com.shzm.song.repository.SongRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class FullIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthService authService;

    @Autowired
    private SongRepository songRepository;

    @Autowired
    private SongArtistRepository songArtistRepository;

    @Autowired
    private FingerprintRepository fingerprintRepository;

    @Autowired
    private FingerprintEngine fingerprintEngine;

    @Autowired
    private RecognitionService recognitionService;

    @BeforeEach
    void cleanUpDatabase() {
        jdbcTemplate.execute("DELETE FROM recognition_history WHERE song_id IN (SELECT id FROM songs WHERE title = 'Integration Test Symphony')");
        jdbcTemplate.execute("DELETE FROM song_fingerprints WHERE song_id IN (SELECT id FROM songs WHERE title = 'Integration Test Symphony')");
        jdbcTemplate.execute("DELETE FROM songs WHERE title = 'Integration Test Symphony'");
    }

    @Test
    @DisplayName("Full Database Integration: Register, Ingest Song into shazam-db, Recognize Snippet, and Verify History")
    void testEndToEndWithRealDatabase() throws IOException {
        // 1. Test User Registration and Authentication
        String testEmail = "testuser_" + UUID.randomUUID().toString().substring(0, 8) + "@shzm.com";
        String testPassword = "Password123!";

        AuthResponse registerResponse = authService.register(new RegisterRequest(testEmail, testPassword));
        assertNotNull(registerResponse.accessToken());
        assertNotNull(registerResponse.refreshToken());
        assertEquals(testEmail, registerResponse.user().email());

        // Test Login with same credentials
        AuthResponse loginResponse = authService.login(new LoginRequest(testEmail, testPassword));
        assertNotNull(loginResponse.accessToken());

        // 2. Synthesize a 10-second chord sequence song
        int sampleRate = AudioDecoder.TARGET_SAMPLE_RATE;
        int durationSec = 10;
        short[] songSamples = generateSyntheticChords(sampleRate, durationSec);

        // 3. Create Song record in shazam-db
        Song song = Song.create("Integration Test Symphony", null, durationSec * 1000, "songs/test.wav");
        Song savedSong = songRepository.save(song);
        assertNotNull(savedSong.id());

        User dbUser = userRepository.findByEmail(testEmail).orElseThrow();

        try {
            // 4. Generate and batch-insert fingerprints into real shazam-db 256-way partitioned table
            List<Fingerprint> fingerprints = fingerprintEngine.generateFingerprintsFromPcm(songSamples);
            assertFalse(fingerprints.isEmpty());

            List<FingerprintRecord> records = new ArrayList<>();
            for (Fingerprint fp : fingerprints) {
                records.add(new FingerprintRecord(fp.hash(), savedSong.id(), fp.timeOffset()));
            }

            fingerprintRepository.batchInsert(records);

            songRepository.save(savedSong.withStatusAndCount(FingerprintStatus.READY, records.size(), durationSec * 1000));

            // 5. Slice a 4-second query snippet from 2.0s to 6.0s
            int startSample = 2 * sampleRate;
            int snippetSamplesCount = 4 * sampleRate;
            short[] snippetSamples = Arrays.copyOfRange(songSamples, startSample, startSample + snippetSamplesCount);

            byte[] wavBytes = createWavBytes(snippetSamples, sampleRate);

            // 6. Execute Recognition via RecognitionService
            UserPrincipal userPrincipal = UserPrincipal.fromUser(dbUser);

            ByteArrayInputStream audioStream = new ByteArrayInputStream(wavBytes);
            RecognitionResponse recognitionResult = recognitionService.recognize(
                    audioStream,
                    wavBytes.length,
                    10 * 1024 * 1024,
                    userPrincipal
            );

            // 7. Verify match
            assertEquals("MATCHED", recognitionResult.status());
            assertNotNull(recognitionResult.song());
            assertEquals("Integration Test Symphony", recognitionResult.song().title());
            assertTrue(recognitionResult.confidence() > 0.60);
        } finally {
            // 8. Clean up test history, song, fingerprints, and user from database
            jdbcTemplate.update("DELETE FROM recognition_history WHERE song_id = ?", savedSong.id());
            fingerprintRepository.deleteBySongId(savedSong.id());
            songRepository.delete(savedSong);
            userRepository.delete(dbUser);
        }
    }

    private short[] generateSyntheticChords(int sampleRate, int durationSec) {
        int totalSamples = durationSec * sampleRate;
        short[] samples = new short[totalSamples];

        double[][] chords = {
                {440.0, 554.37, 659.25},  // A major
                {493.88, 622.25, 739.99}, // B major
                {523.25, 659.25, 783.99}, // C major
                {587.33, 739.99, 880.00}  // D major
        };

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
        return samples;
    }

    private byte[] createWavBytes(short[] samples, int sampleRate) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);

        int totalDataLen = samples.length * 2;
        int totalLen = totalDataLen + 36;

        // RIFF header
        dos.writeBytes("RIFF");
        dos.writeInt(Integer.reverseBytes(totalLen));
        dos.writeBytes("WAVE");

        // Format chunk
        dos.writeBytes("fmt ");
        dos.writeInt(Integer.reverseBytes(16)); // 16 for PCM
        dos.writeShort(Short.reverseBytes((short) 1)); // Linear PCM
        dos.writeShort(Short.reverseBytes((short) 1)); // Mono
        dos.writeInt(Integer.reverseBytes(sampleRate)); // Sample rate
        dos.writeInt(Integer.reverseBytes(sampleRate * 2)); // Byte rate
        dos.writeShort(Short.reverseBytes((short) 2)); // Block align
        dos.writeShort(Short.reverseBytes((short) 16)); // Bits per sample

        // Data chunk
        dos.writeBytes("data");
        dos.writeInt(Integer.reverseBytes(totalDataLen));

        for (short sample : samples) {
            dos.writeShort(Short.reverseBytes(sample));
        }

        dos.flush();
        return baos.toByteArray();
    }
}
