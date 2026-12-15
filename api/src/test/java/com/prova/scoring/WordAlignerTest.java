package com.prova.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class WordAlignerTest {

    @Test
    void shouldScorePerfectReadingAs100() {
        var a = WordAligner.align(List.of("bir", "iki", "üç"), List.of("bir", "iki", "üç"));

        assertThat(a.accuracyPercent()).isEqualTo(100.0);
        assertThat(a.steps()).extracting(WordAligner.Step::op).containsOnly(WordAligner.Op.MATCH);
    }

    @Test
    void shouldCountSkippedWrongAndInsertedWords() {
        var expected = List.of("bugün", "hava", "çok", "güzel", "değil", "mi");
        var recognized = List.of("bugün", "hava", "çok", "güzal", "mi", "acaba");

        var a = WordAligner.align(expected, recognized);

        assertThat(a.wrong()).isEqualTo(1);
        assertThat(a.skipped()).isEqualTo(1);
        assertThat(a.inserted()).isEqualTo(1);
        assertThat(a.accuracyPercent()).isCloseTo(50.0, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void shouldClampAccuracyAtZero() {
        var a = WordAligner.align(List.of("a"), List.of("x", "y", "z"));

        assertThat(a.accuracyPercent()).isZero();
    }

    @Test
    void shouldMapRecognizedToExpectedIndexes() {
        var a = WordAligner.align(List.of("a", "b", "c"), List.of("a", "x", "b", "c"));

        assertThat(a.expectedIndexByRecognized(4)).containsExactly(0, -1, 1, 2);
    }

    @Test
    void shouldReturnNullAccuracyWithoutExpectedText() {
        assertThat(WordAligner.align(List.of(), List.of("a")).accuracyPercent()).isNull();
    }
}
