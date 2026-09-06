package com.shzm.audio;

import com.shzm.common.exception.InvalidAudioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;

@Component
public class AudioValidator {

    private static final Logger log = LoggerFactory.getLogger(AudioValidator.class);

    private final Tika tika = new Tika();

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "audio/x-wav",
            "audio/wav",
            "audio/wave",
            "audio/mpeg",
            "audio/mp3",
            "audio/mp4",
            "audio/x-m4a",
            "audio/aac",
            "audio/ogg",
            "audio/flac",
            "audio/x-flac",
            "application/octet-stream" // some mobile devices upload audio as generic binary
    );

    public void validateAudioStream(InputStream inputStream, long sizeBytes, long maxSizeBytes) {
        if (sizeBytes <= 0) {
            throw new InvalidAudioException("Uploaded audio file is empty.");
        }

        if (sizeBytes > maxSizeBytes) {
            throw new InvalidAudioException(
                    "Audio file size exceeds maximum limit of " + (maxSizeBytes / (1024 * 1024)) + " MB."
            );
        }

        if (!inputStream.markSupported()) {
            throw new IllegalArgumentException("InputStream must support mark/reset for MIME detection.");
        }

        try {
            inputStream.mark(8192);
            String detectedType = tika.detect(inputStream);
            inputStream.reset();

            log.debug("Detected audio MIME type: {}", detectedType);

            boolean isAllowed = ALLOWED_MIME_TYPES.stream()
                    .anyMatch(allowed -> detectedType.equalsIgnoreCase(allowed) || detectedType.startsWith("audio/"));

            if (!isAllowed) {
                throw new InvalidAudioException("Unsupported audio format: " + detectedType);
            }
        } catch (IOException ex) {
            throw new InvalidAudioException("Failed to read audio stream for validation.", ex);
        }
    }
}
