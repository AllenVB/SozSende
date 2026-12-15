package com.prova.analysis;

import com.prova.scoring.ClarityScorer;
import com.prova.scoring.ConfidenceClarityScorer;
import com.prova.scoring.ScoringConfig;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class ScoringConfiguration {

    @Bean
    ScoringConfig scoringConfig(AnalysisProperties properties, ResourceLoader loader, JsonMapper json) {
        try (InputStream in = loader.getResource(properties.scoringConfig()).getInputStream()) {
            return json.readValue(in, ScoringConfig.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load scoring config " + properties.scoringConfig(), e);
        }
    }

    @Bean
    ClarityScorer clarityScorer() {
        return new ConfidenceClarityScorer();
    }
}
