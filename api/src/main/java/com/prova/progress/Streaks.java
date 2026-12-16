package com.prova.progress;

import java.time.LocalDate;
import java.util.Set;

/** Daily practice streak (SPEC 3 phase 3). Pure. */
public final class Streaks {

    private Streaks() {
    }

    /**
     * Consecutive practice days ending today, or yesterday when today has no practice yet (the streak is
     * still alive until the day is over).
     */
    public static int current(Set<LocalDate> practiceDays, LocalDate today) {
        LocalDate day = practiceDays.contains(today) ? today : today.minusDays(1);
        int count = 0;
        while (practiceDays.contains(day)) {
            count++;
            day = day.minusDays(1);
        }
        return count;
    }
}
