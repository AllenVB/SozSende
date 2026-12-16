package com.prova.progress;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StreaksTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

    @Test
    void shouldCountConsecutiveDaysEndingToday() {
        assertThat(Streaks.current(Set.of(TODAY, TODAY.minusDays(1), TODAY.minusDays(2), TODAY.minusDays(4)), TODAY))
                .isEqualTo(3);
    }

    @Test
    void shouldKeepStreakAliveWhenOnlyYesterdayPractised() {
        assertThat(Streaks.current(Set.of(TODAY.minusDays(1), TODAY.minusDays(2)), TODAY)).isEqualTo(2);
    }

    @Test
    void shouldBeZeroWhenLastPracticeWasBeforeYesterday() {
        assertThat(Streaks.current(Set.of(TODAY.minusDays(2)), TODAY)).isZero();
        assertThat(Streaks.current(Set.of(), TODAY)).isZero();
    }
}
