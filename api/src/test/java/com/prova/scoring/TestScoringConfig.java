package com.prova.scoring;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import tools.jackson.databind.json.JsonMapper;

final class TestScoringConfig {

    private static ScoringConfig cached;

    private TestScoringConfig() {
    }

    static synchronized ScoringConfig load() {
        if (cached == null) {
            try (InputStream in = TestScoringConfig.class.getResourceAsStream("/scoring/scoring-v1.json")) {
                cached = JsonMapper.builder().build().readValue(in, ScoringConfig.class);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return cached;
    }
}
