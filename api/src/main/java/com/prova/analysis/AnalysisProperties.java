package com.prova.analysis;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "prova.analysis")
public record AnalysisProperties(
        @DefaultValue("true") boolean workerEnabled,
        @DefaultValue("3") int maxTries,
        @DefaultValue("10s") Duration firstBackoff,
        @DefaultValue("5m") Duration lease,
        @DefaultValue("classpath:scoring/scoring-v1.json") String scoringConfig) {

    /** 10 s, 40 s, 160 s, ... */
    public Duration backoffFor(int retryCount) {
        return firstBackoff.multipliedBy((long) Math.pow(4, retryCount));
    }
}
