package com.prova.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ScorerTest {

    private final ScoringConfig config = TestScoringConfig.load();

    private static CriterionScore c(Criterion criterion, Double score, int weight) {
        return new CriterionScore(criterion, score, weight, null);
    }

    @Nested
    class SpecExamples {

        @Test
        void shouldScoreReadingExampleAs82point5() {
            var criteria = List.of(c(Criterion.ACCURACY, 90.0, 35), c(Criterion.CLARITY, 80.0, 30),
                    c(Criterion.FLUENCY, 60.0, 20), c(Criterion.TEMPO, 100.0, 15));

            assertThat(Scorer.total(criteria)).isEqualByComparingTo(new BigDecimal("82.5"));
        }

        @Test
        void shouldExcludeCameraFromDenominatorWhenCameraIsOff() {
            var criteria = List.of(c(Criterion.CONTENT, 80.0, 35), c(Criterion.CLARITY, 70.0, 15),
                    c(Criterion.FLUENCY, 60.0, 25), c(Criterion.TEMPO, 100.0, 10), c(Criterion.CAMERA, null, 15));

            assertThat(Scorer.total(criteria)).isEqualByComparingTo(new BigDecimal("74.7"));
        }

        @Test
        void shouldIncludeCameraWhenMeasured() {
            var criteria = List.of(c(Criterion.CONTENT, 80.0, 35), c(Criterion.CLARITY, 70.0, 15),
                    c(Criterion.FLUENCY, 60.0, 25), c(Criterion.TEMPO, 100.0, 10), c(Criterion.CAMERA, 80.0, 15));

            assertThat(Scorer.total(criteria)).isEqualByComparingTo(new BigDecimal("75.5"));
        }

        @Test
        void shouldReadWeightsFromConfig() {
            assertThat(config.weight(ScoringMode.READING, Criterion.ACCURACY)).isEqualTo(35);
            assertThat(config.weight(ScoringMode.INTERVIEW, Criterion.CONTENT)).isEqualTo(35);
            assertThat(config.weight(ScoringMode.READING, Criterion.CAMERA)).isZero();
        }
    }

    @Nested
    class Tempo {

        @Test
        void shouldGiveFullScoreInsideBand() {
            assertThat(Scorer.tempo(5.0, ScoringMode.READING, config)).isEqualTo(100.0);
            assertThat(Scorer.tempoLabel(5.0, ScoringMode.READING, config)).isEqualTo(Scorer.TEMPO_GOOD);
        }

        @Test
        void shouldDeductFourPointsPerTenthOutsideBand() {
            assertThat(Scorer.tempo(3.5, ScoringMode.READING, config)).isCloseTo(80.0, org.assertj.core.data.Offset.offset(1e-9));
            assertThat(Scorer.tempo(6.5, ScoringMode.INTERVIEW, config)).isCloseTo(80.0, org.assertj.core.data.Offset.offset(1e-9));
            assertThat(Scorer.tempoLabel(6.5, ScoringMode.INTERVIEW, config)).isEqualTo(Scorer.TEMPO_FAST);
        }

        @Test
        void shouldNotGoBelowZero() {
            assertThat(Scorer.tempo(0.5, ScoringMode.READING, config)).isZero();
        }

        @Test
        void shouldBeUnmeasuredWithoutRate() {
            assertThat(Scorer.tempo(null, ScoringMode.READING, config)).isNull();
        }
    }

    @Nested
    class Fluency {

        private SpeechMetrics metrics(long spanMs, int fillerSounds, java.util.Map<String, Integer> fillerWords,
                int pauses, int reps) {
            var pauseList = java.util.stream.IntStream.range(0, pauses)
                    .mapToObj(i -> new SpeechMetrics.Pause(i * 1000L, 3000)).toList();
            var repList = java.util.stream.IntStream.range(0, reps)
                    .mapToObj(i -> new SpeechMetrics.Repetition("ve", i * 1000L)).toList();
            return new SpeechMetrics(50, spanMs, spanMs, 100, 4.0, 0.9, fillerSounds, fillerSounds, 0,
                    fillerWords, pauseList, repList, null);
        }

        @Test
        void shouldAllowTwoFillerWordsPerMinute() {
            assertThat(Scorer.fluency(metrics(60_000, 0, java.util.Map.of("yani", 2), 0, 0), config)).isEqualTo(100.0);
        }

        @Test
        void shouldPenaliseEachPenaltyType() {
            // 1 min: 2 sounds (8) + 4 filler words, 2 free (6) + 1 pause (3) + 1 repetition (3) = 20
            var m = metrics(60_000, 2, java.util.Map.of("yani", 4), 1, 1);

            assertThat(Scorer.fluency(m, config)).isCloseTo(80.0, org.assertj.core.data.Offset.offset(1e-9));
        }

        @Test
        void shouldNormalisePerMinute() {
            // 2 min: 4 filler sounds = 2/min → 8 points
            var m = metrics(120_000, 4, java.util.Map.of(), 0, 0);

            assertThat(Scorer.fluency(m, config)).isCloseTo(92.0, org.assertj.core.data.Offset.offset(1e-9));
        }
    }

    @Nested
    class Sufficiency {

        private SpeechMetrics metrics(int words, long spanMs) {
            return new SpeechMetrics(words, spanMs, spanMs, words * 2, 4.0, 0.9, 0, 0, 0, java.util.Map.of(),
                    List.of(), List.of(), null);
        }

        @Test
        void shouldRejectSilence() {
            assertThat(Scorer.checkSufficient(metrics(0, 0), 20.0, config)).contains(InsufficientReason.TOO_FEW_WORDS);
        }

        @Test
        void shouldRejectShortSpeech() {
            assertThat(Scorer.checkSufficient(metrics(6, 2500), 20.0, config)).contains(InsufficientReason.TOO_SHORT);
        }

        @Test
        void shouldRejectNoisyAudio() {
            assertThat(Scorer.checkSufficient(metrics(20, 10_000), 2.0, config)).contains(InsufficientReason.TOO_NOISY);
        }

        @Test
        void shouldAcceptNormalSpeech() {
            assertThat(Scorer.checkSufficient(metrics(20, 10_000), 25.0, config)).isEmpty();
        }
    }

    @Nested
    class PriorityFixSelection {

        @Test
        void shouldPickLargestWeightedGap() {
            // fluency (100-60)*20=800 beats clarity (100-80)*30=600 and accuracy (100-90)*35=350
            var metrics = new SpeechMetrics(30, 60_000, 60_000, 60, 5.0, 0.86, 0, 0, 0,
                    java.util.Map.of("yani", 6), List.of(), List.of(), WordAligner.align(List.of("a"), List.of("a")));
            var inputs = new Scorer.Inputs(ScoringMode.READING, metrics, null, null);
            var criteria = List.of(c(Criterion.ACCURACY, 90.0, 35), c(Criterion.CLARITY, 80.0, 30),
                    c(Criterion.FLUENCY, 60.0, 20), c(Criterion.TEMPO, 100.0, 15));

            PriorityFix fix = Scorer.priorityFix(inputs, criteria, config);

            assertThat(fix.criterion()).isEqualTo(Criterion.FLUENCY);
            assertThat(fix.code()).isEqualTo("FILLER_WORDS");
            assertThat(fix.params()).containsEntry("word", "yani").containsEntry("count", 6);
        }

        @Test
        void shouldReturnNullWhenEverythingIsPerfect() {
            var metrics = new SpeechMetrics(30, 60_000, 60_000, 60, 5.0, 0.99, 0, 0, 0, java.util.Map.of(),
                    List.of(), List.of(), null);
            var inputs = new Scorer.Inputs(ScoringMode.READING, metrics, null, null);

            assertThat(Scorer.priorityFix(inputs, List.of(c(Criterion.TEMPO, 100.0, 15)), config)).isNull();
        }
    }

    @Test
    void shouldBeDeterministicForSameInput() {
        var words = List.of(new Word("bugün", 0, 500, 0.9), new Word("hava", 600, 900, 0.8),
                new Word("çok", 1000, 1200, 0.95), new Word("güzel", 1300, 1700, 0.9),
                new Word("yani", 1800, 2100, 0.9), new Word("dışarı", 2200, 2600, 0.9),
                new Word("çıkalım", 2700, 3400, 0.9));
        var input = new MetricsCalculator.Input(ScoringMode.READING, words, List.of(),
                "Bugün hava çok güzel, dışarı çıkalım.");

        ScoreCard first = Scorer.score(new Scorer.Inputs(ScoringMode.READING,
                MetricsCalculator.calculate(input, config), null, null), config, new ConfidenceClarityScorer());
        ScoreCard second = Scorer.score(new Scorer.Inputs(ScoringMode.READING,
                MetricsCalculator.calculate(input, config), null, null), config, new ConfidenceClarityScorer());

        assertThat(first).isEqualTo(second);
        assertThat(first.scoringVersion()).isEqualTo(config.version());
    }
}
