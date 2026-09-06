package com.shzm.fingerprint.domain;

public record FingerprintMatch(
        Long songId,
        int dbTimeOffset,
        int queryTimeOffset
) {}
