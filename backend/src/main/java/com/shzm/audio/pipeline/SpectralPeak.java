package com.shzm.audio.pipeline;

public record SpectralPeak(
        int timeFrame,
        int frequencyBin,
        double magnitude
) {}
