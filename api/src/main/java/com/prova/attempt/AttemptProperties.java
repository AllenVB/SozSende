package com.prova.attempt;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Recording limits (SPEC 3.1) and per-user quotas (SPEC 8, 10). */
@ConfigurationProperties(prefix = "prova.attempts")
public record AttemptProperties(
        @DefaultValue("5000") int minDurationMs,
        @DefaultValue("90000") int maxReadingMs,
        @DefaultValue("120000") int maxInterviewMs,
        /** Largest accepted upload; a 2 minute AAC recording is about 1 MB, uncompressed WAV a few MB. */
        @DefaultValue("26214400") long maxUploadBytes,
        @DefaultValue("30") int dailyAnalysisLimit,
        @DefaultValue("7") int guestScoredAttempts,
        /** Scores show a "beta" label until instructor calibration meets its target (SPEC 12). */
        @DefaultValue("true") boolean scoresBeta,
        @DefaultValue("Europe/Istanbul") ZoneId zone) {
}
