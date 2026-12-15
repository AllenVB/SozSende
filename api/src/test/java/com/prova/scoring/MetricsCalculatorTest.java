package com.prova.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MetricsCalculatorTest {

    private final ScoringConfig config = TestScoringConfig.load();

    /** Words of 400 ms with 100 ms gaps unless a custom gap is inserted. */
    private static List<Word> words(String... texts) {
        List<Word> out = new ArrayList<>();
        long t = 0;
        for (String text : texts) {
            out.add(new Word(text, t, t + 400, 0.9));
            t += 500;
        }
        return out;
    }

    @Test
    void shouldComputeTempoInSyllablesPerSecond() {
        // "merhaba dünya" = 5 syllables over 0..900 ms
        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.INTERVIEW,
                words("merhaba", "dünya"), List.of(), null), config);

        assertThat(m.syllables()).isEqualTo(5);
        assertThat(m.speechSpanMs()).isEqualTo(900);
        assertThat(m.syllablesPerSecond()).isCloseTo(5 / 0.9, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void shouldCountFillerWordsAndRecognizedFillerSounds() {
        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.INTERVIEW,
                words("ben", "ııı", "yani", "projede", "şey", "yani", "çalıştım"), List.of(), null), config);

        assertThat(m.fillerSoundsRecognized()).isEqualTo(1);
        assertThat(m.fillerWords()).containsEntry("yani", 2).containsEntry("şey", 1);
        assertThat(m.wordCount()).isEqualTo(6);
    }

    @Test
    void shouldDetectFillerSoundInVoicedGapThatRecognizerDropped() {
        var w = List.of(new Word("ben", 0, 400, 0.9), new Word("geldim", 1500, 1900, 0.9));
        // 600 ms of voice inside the 1.1 s gap → filler candidate, not a silent pause
        var voiced = List.of(new Interval(0, 400), new Interval(600, 1200), new Interval(1500, 1900));

        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.READING, w, voiced, "ben geldim"),
                config);

        assertThat(m.fillerSoundsFromVoicedGaps()).isEqualTo(1);
        assertThat(m.longPauses()).isEmpty();
    }

    @Test
    void shouldIgnoreShortVoicedBlipsInGap() {
        var w = List.of(new Word("ben", 0, 400, 0.9), new Word("geldim", 1500, 1900, 0.9));
        var voiced = List.of(new Interval(700, 850));

        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.INTERVIEW, w, voiced, null), config);

        assertThat(m.fillerSoundsFromVoicedGaps()).isZero();
    }

    @Test
    void shouldFlagLongPauseInReadingExceptAfterPunctuation() {
        var w = List.of(new Word("geldim", 0, 400, 0.9), new Word("gördüm", 1400, 1800, 0.9),
                new Word("yendim", 2800, 3200, 0.9));

        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.READING, w, List.of(),
                "Geldim, gördüm yendim."), config);

        // the pause after "geldim," is allowed; the one after "gördüm" is not
        assertThat(m.longPauses()).singleElement().satisfies(p -> {
            assertThat(p.startMs()).isEqualTo(1800);
            assertThat(p.durationMs()).isEqualTo(1000);
        });
    }

    @Test
    void shouldUseTwoSecondThresholdInInterview() {
        var w = List.of(new Word("evet", 0, 400, 0.9), new Word("tabii", 1900, 2300, 0.9),
                new Word("ki", 4500, 4700, 0.9));

        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.INTERVIEW, w, List.of(), null),
                config);

        assertThat(m.longPauses()).hasSize(1);
    }

    @Test
    void shouldCountRepetitionsButNotReduplications() {
        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.INTERVIEW,
                words("ben", "ben", "yavaş", "yavaş", "anlattım", "anlattım"), List.of(), null), config);

        assertThat(m.repetitions()).extracting(SpeechMetrics.Repetition::word).containsExactly("ben", "anlattım");
    }

    @Test
    void shouldAlignAgainstExpectedTextAndIgnoreFillerSounds() {
        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.READING,
                words("bugün", "ııı", "hava", "çok", "güzel"), List.of(), "Bugün hava çok güzel."), config);

        assertThat(m.alignment().accuracyPercent()).isEqualTo(100.0);
    }

    @Test
    void shouldAverageConfidenceAndLeaveItNullWhenUnknown() {
        var withConfidence = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.INTERVIEW,
                List.of(new Word("a", 0, 100, 0.8), new Word("b", 200, 300, 0.6)), List.of(), null), config);
        var without = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.INTERVIEW,
                List.of(new Word("a", 0, 100, null)), List.of(), null), config);

        assertThat(withConfidence.meanConfidence()).isCloseTo(0.7, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(without.meanConfidence()).isNull();
    }

    @Test
    void shouldSplitNumberWordsAcrossTheirTiming() {
        var m = MetricsCalculator.calculate(new MetricsCalculator.Input(ScoringMode.READING,
                List.of(new Word("2024", 0, 1000, 0.9)), List.of(), "iki bin yirmi dört"), config);

        assertThat(m.wordCount()).isEqualTo(4);
        assertThat(m.alignment().accuracyPercent()).isEqualTo(100.0);
    }
}
