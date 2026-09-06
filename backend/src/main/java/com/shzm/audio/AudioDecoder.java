package com.shzm.audio;

import com.shzm.common.exception.InvalidAudioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
public class AudioDecoder {

    private static final Logger log = LoggerFactory.getLogger(AudioDecoder.class);

    public static final int TARGET_SAMPLE_RATE = 11025; // 11.025 kHz
    public static final int TARGET_CHANNELS = 1;        // Mono

    private static final int MAX_DURATION_SECONDS = 600; // 10 minutes
    private static final int MAX_PCM_BYTES = MAX_DURATION_SECONDS * TARGET_SAMPLE_RATE * 2; // 16-bit = 2 bytes per sample

    public short[] decodeToPcm(InputStream audioInputStream) {
        Path tempInputFile = null;
        Path tempOutputFile = null;

        try {
            tempInputFile = Files.createTempFile("shzm-input-" + UUID.randomUUID(), ".tmp");
            tempOutputFile = Files.createTempFile("shzm-output-" + UUID.randomUUID(), ".raw");

            Files.copy(audioInputStream, tempInputFile, StandardCopyOption.REPLACE_EXISTING);

            // Execute FFmpeg with safe argument array (no shell string concatenation)
            ProcessBuilder processBuilder = new ProcessBuilder(
                    "ffmpeg",
                    "-y",
                    "-v", "error",
                    "-i", tempInputFile.toAbsolutePath().toString(),
                    "-ac", String.valueOf(TARGET_CHANNELS),
                    "-ar", String.valueOf(TARGET_SAMPLE_RATE),
                    "-f", "s16le",
                    "-acodec", "pcm_s16le",
                    tempOutputFile.toAbsolutePath().toString()
            );

            processBuilder.redirectErrorStream(true);
            Process process = processBuilder.start();

            boolean finished = process.waitFor(30, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new InvalidAudioException("Audio decoding timed out after 30 seconds.");
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                throw new InvalidAudioException("FFmpeg failed to decode audio file (exit code " + exitCode + ").");
            }

            long outputSize = Files.size(tempOutputFile);
            if (outputSize <= 0) {
                throw new InvalidAudioException("Decoded audio produced zero PCM samples.");
            }
            if (outputSize > MAX_PCM_BYTES) {
                throw new InvalidAudioException("Decoded audio exceeds maximum duration limit of " + MAX_DURATION_SECONDS + " seconds.");
            }

            byte[] pcmBytes = Files.readAllBytes(tempOutputFile);
            return convertPcmBytesToShorts(pcmBytes);

        } catch (IOException | InterruptedException ex) {
            log.error("Exception during audio decoding: {}", ex.getMessage(), ex);
            Thread.currentThread().interrupt();
            throw new InvalidAudioException("Failed to decode audio file.", ex);
        } finally {
            cleanupTempFile(tempInputFile);
            cleanupTempFile(tempOutputFile);
        }
    }

    private short[] convertPcmBytesToShorts(byte[] pcmBytes) {
        int sampleCount = pcmBytes.length / 2;
        short[] samples = new short[sampleCount];
        ByteBuffer buffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < sampleCount; i++) {
            samples[i] = buffer.getShort();
        }
        return samples;
    }

    private void cleanupTempFile(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
                // Best effort cleanup
            }
        }
    }
}
