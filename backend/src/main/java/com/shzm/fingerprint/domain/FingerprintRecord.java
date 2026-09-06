package com.shzm.fingerprint.domain;

public record FingerprintRecord(
        int hash,
        Long songId,
        int timeOffset
) {}
