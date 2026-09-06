package com.shzm.audio.pipeline;

import org.apache.commons.math3.complex.Complex;
import org.apache.commons.math3.transform.DftNormalization;
import org.apache.commons.math3.transform.FastFourierTransformer;
import org.apache.commons.math3.transform.TransformType;
import org.springframework.stereotype.Component;

@Component
public class SpectrogramBuilder {

    public static final int WINDOW_SIZE = 2048; // Must be power of 2 for Radix-2 FFT
    public static final int HOP_SIZE = 512;     // 75% overlap for high time-resolution
    public static final int FREQUENCY_BINS = WINDOW_SIZE / 2; // 1024 bins (0..5512.5 Hz)

    private final FastFourierTransformer transformer = new FastFourierTransformer(DftNormalization.STANDARD);
    private final double[] hannWindow = computeHannWindow(WINDOW_SIZE);

    public double[][] buildLogSpectrogram(short[] samples) {
        if (samples == null || samples.length < WINDOW_SIZE) {
            return new double[0][0];
        }

        int totalFrames = (samples.length - WINDOW_SIZE) / HOP_SIZE + 1;
        double[][] spectrogram = new double[totalFrames][FREQUENCY_BINS];

        double[] windowBuffer = new double[WINDOW_SIZE];

        for (int frameIdx = 0; frameIdx < totalFrames; frameIdx++) {
            int startSample = frameIdx * HOP_SIZE;

            // Apply Hann window and normalize 16-bit short to [-1.0, 1.0]
            for (int i = 0; i < WINDOW_SIZE; i++) {
                double sampleNorm = (double) samples[startSample + i] / 32768.0;
                windowBuffer[i] = sampleNorm * hannWindow[i];
            }

            // Perform FFT
            Complex[] complexSpectrum = transformer.transform(windowBuffer, TransformType.FORWARD);

            // Compute Log-Magnitude (dB scale) for the positive half of frequency bins
            for (int bin = 0; bin < FREQUENCY_BINS; bin++) {
                double real = complexSpectrum[bin].getReal();
                double imag = complexSpectrum[bin].getImaginary();
                double magnitude = Math.sqrt(real * real + imag * imag);

                // Floor to 1e-9 to avoid log(0)
                double magnitudeDb = 20.0 * Math.log10(Math.max(magnitude, 1e-9));
                spectrogram[frameIdx][bin] = magnitudeDb;
            }
        }

        return spectrogram;
    }

    private static double[] computeHannWindow(int size) {
        double[] window = new double[size];
        for (int n = 0; n < size; n++) {
            window[n] = 0.5 * (1.0 - Math.cos(2.0 * Math.PI * n / (size - 1)));
        }
        return window;
    }
}
