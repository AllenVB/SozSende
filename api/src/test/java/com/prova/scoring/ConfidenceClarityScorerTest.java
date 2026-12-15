package com.prova.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.assertj.core.data.Offset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConfidenceClarityScorerTest {

    private final ScoringConfig config = TestScoringConfig.load();

    @ParameterizedTest
    @CsvSource({"0.40, 0", "0.50, 0", "0.725, 50", "0.95, 100", "0.99, 100"})
    void shouldMapConfidenceLinearly(double confidence, double expected) {
        var m = new SpeechMetrics(10, 5000, 5000, 20, 4.0, confidence, 0, 0, 0, Map.of(), List.of(), List.of(), null);

        assertThat(new ConfidenceClarityScorer().score(m, config)).isCloseTo(expected, Offset.offset(1e-9));
    }
}
