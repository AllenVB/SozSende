package com.prova.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class FixedWindowLimiterTest {

    static final class MovableClock extends Clock {
        Instant now = Instant.parse("2026-12-15T10:00:10Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void shouldRejectRequestsOverLimitWithinOneMinute() {
        FixedWindowLimiter limiter = new FixedWindowLimiter(new MovableClock());

        assertThat(limiter.tryAcquire("k", 2)).isTrue();
        assertThat(limiter.tryAcquire("k", 2)).isTrue();
        assertThat(limiter.tryAcquire("k", 2)).isFalse();
        assertThat(limiter.tryAcquire("other", 2)).as("keys are independent").isTrue();
    }

    @Test
    void shouldAllowAgainWhenNextWindowStarts() {
        MovableClock clock = new MovableClock();
        FixedWindowLimiter limiter = new FixedWindowLimiter(clock);
        limiter.tryAcquire("k", 1);

        clock.now = clock.now.plus(Duration.ofSeconds(50));

        assertThat(limiter.tryAcquire("k", 1)).isTrue();
    }

    @Test
    void shouldReportSecondsLeftInWindow() {
        FixedWindowLimiter limiter = new FixedWindowLimiter(new MovableClock());

        assertThat(limiter.secondsToReset()).isEqualTo(50);
    }
}
