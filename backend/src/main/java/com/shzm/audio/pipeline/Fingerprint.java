package com.shzm.audio.pipeline;

public record Fingerprint(
        int hash,
        int timeOffset
) {}
