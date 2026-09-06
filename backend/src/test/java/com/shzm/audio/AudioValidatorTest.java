package com.shzm.audio;

import com.shzm.common.exception.InvalidAudioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class AudioValidatorTest {

    private AudioValidator audioValidator;

    @BeforeEach
    void setUp() {
        audioValidator = new AudioValidator();
    }

    @Test
    @DisplayName("Empty stream throws InvalidAudioException")
    void testEmptyStream() {
        ByteArrayInputStream emptyStream = new ByteArrayInputStream(new byte[0]);
        assertThrows(InvalidAudioException.class, () ->
                audioValidator.validateAudioStream(emptyStream, 0, 1024 * 1024));
    }

    @Test
    @DisplayName("Oversized stream throws InvalidAudioException")
    void testOversizedStream() {
        ByteArrayInputStream stream = new ByteArrayInputStream(new byte[200]);
        assertThrows(InvalidAudioException.class, () ->
                audioValidator.validateAudioStream(stream, 200, 100)); // max is 100
    }

    @Test
    @DisplayName("Non-audio plain text stream throws InvalidAudioException")
    void testPlainTextStream() {
        byte[] textBytes = "This is definitely not an audio file, it is plain text.".getBytes(StandardCharsets.UTF_8);
        ByteArrayInputStream stream = new ByteArrayInputStream(textBytes);

        assertThrows(InvalidAudioException.class, () ->
                audioValidator.validateAudioStream(stream, textBytes.length, 1024 * 1024));
    }

    @Test
    @DisplayName("Valid synthetic WAV header is accepted")
    void testValidWavHeader() {
        // Construct minimal standard 44-byte WAV header
        byte[] wavHeader = new byte[44];
        // "RIFF"
        wavHeader[0] = 'R'; wavHeader[1] = 'I'; wavHeader[2] = 'F'; wavHeader[3] = 'F';
        // "WAVE"
        wavHeader[8] = 'W'; wavHeader[9] = 'A'; wavHeader[10] = 'V'; wavHeader[11] = 'E';
        // "fmt "
        wavHeader[12] = 'f'; wavHeader[13] = 'm'; wavHeader[14] = 't'; wavHeader[15] = ' ';
        wavHeader[16] = 16; // Subchunk1Size (16 for PCM)
        wavHeader[20] = 1;  // AudioFormat (1 = PCM)
        wavHeader[22] = 1;  // NumChannels (1 = Mono)
        // SampleRate (11025)
        wavHeader[24] = (byte) 0x11; wavHeader[25] = (byte) 0x2B;
        wavHeader[34] = 16; // BitsPerSample
        // "data"
        wavHeader[36] = 'd'; wavHeader[37] = 'a'; wavHeader[38] = 't'; wavHeader[39] = 'a';

        ByteArrayInputStream stream = new ByteArrayInputStream(wavHeader);
        assertDoesNotThrow(() ->
                audioValidator.validateAudioStream(stream, wavHeader.length, 1024 * 1024));
    }
}
