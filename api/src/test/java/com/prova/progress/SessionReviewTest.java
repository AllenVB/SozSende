package com.prova.progress;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.progress.SessionReview.Measured;
import com.prova.progress.SessionReview.ScoredAnswer;
import com.prova.scoring.Criterion;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionReviewTest {

    static final double PASS = 70;

    static ScoredAnswer answer(String question, double total, double content, double fluency, double tempo) {
        return new ScoredAnswer(UUID.randomUUID(), question, false, BigDecimal.valueOf(total),
                List.of(new Measured(Criterion.CONTENT, content, 35), new Measured(Criterion.FLUENCY, fluency, 25),
                        new Measured(Criterion.TEMPO, tempo, 10)));
    }

    @Test
    void shouldRoundAverageHalfUpToOneDecimal() {
        assertThat(SessionReview.average(List.of(answer("a", 70.1, 0, 0, 0), answer("b", 70.0, 0, 0, 0))))
                .contains(new BigDecimal("70.1"));
        assertThat(SessionReview.average(List.of())).isEmpty();
    }

    @Test
    void shouldPickTheCriterionThatLosesMostPointsAcrossAnswers() {
        ScoredAnswer first = answer("a", 75, 80, 60, 20);
        ScoredAnswer second = answer("b", 70, 80, 50, 40);
        ScoredAnswer third = answer("c", 80, 80, 90, 30);

        // Tempo has the lowest average, but its small weight costs less than content and fluency do.
        assertThat(SessionReview.weakness(List.of(first, second, third), PASS)).hasValueSatisfying(w -> {
            assertThat(w.criterion()).isEqualTo(Criterion.FLUENCY);
            assertThat(w.average()).isEqualByComparingTo("66.7");
            assertThat(w.belowPass()).isEqualTo(2);
            assertThat(w.measured()).isEqualTo(3);
            assertThat(w.lowestAttemptId()).isEqualTo(second.attemptId());
        });
    }

    @Test
    void shouldReportNoWeaknessWhenEverythingIsStrongOrNothingWasScored() {
        assertThat(SessionReview.weakness(List.of(answer("a", 95, 95, 92, 100)), PASS)).isEmpty();
        assertThat(SessionReview.weakness(List.of(), PASS)).isEmpty();
    }

    @Test
    void shouldNameABestAnswerOnlyAmongSeveral() {
        ScoredAnswer low = answer("a", 60, 60, 60, 60);
        ScoredAnswer high = answer("b", 80, 80, 80, 80);

        assertThat(SessionReview.best(List.of(low, high))).contains(high);
        assertThat(SessionReview.best(List.of(low))).isEmpty();
    }

    @Test
    void shouldSuggestRetryingTheLowestMainQuestionBelowThePassScore() {
        ScoredAnswer main = answer("a", 60, 60, 60, 60);
        ScoredAnswer followUp = new ScoredAnswer(UUID.randomUUID(), "f", true, BigDecimal.valueOf(30), List.of());

        assertThat(SessionReview.retry(List.of(answer("b", 65, 0, 0, 0), main, followUp), PASS)).contains(main);
        assertThat(SessionReview.retry(List.of(answer("b", 70, 0, 0, 0), followUp), PASS)).isEmpty();
    }
}
