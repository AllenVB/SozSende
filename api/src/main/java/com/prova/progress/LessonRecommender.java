package com.prova.progress;

import com.prova.scoring.Criterion;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Picks the one lesson to suggest next (SPEC 3 phase 3, 6 home). Pure: callers load the data.
 * Order: a lesson due for review today; else the unit that trains the weakest recent criterion;
 * else the next lesson on the path.
 */
public final class LessonRecommender {

    /** Criteria a lesson unit can train; camera has no unit. */
    static final List<Criterion> TRAINABLE = List.of(Criterion.CONTENT, Criterion.ACCURACY, Criterion.CLARITY,
            Criterion.FLUENCY, Criterion.TEMPO);
    /** Above this recent average nothing is weak enough to steer the suggestion. */
    static final double STRONG_ENOUGH = 90;

    public enum Status { LOCKED, OPEN, COMPLETED }

    public enum Reason { REVIEW_DUE, WEAK_CRITERION, NEXT_IN_PATH }

    public record LessonState(String lessonId, String unitId, int unitPosition, int position, String focus,
            Status status, Double bestScore, LocalDate reviewAt) {
    }

    public record Recommendation(String lessonId, String unitId, Reason reason, Criterion criterion) {
    }

    private LessonRecommender() {
    }

    /** Lowest recent average among trainable criteria; empty when nothing was measured or all are strong. */
    public static Optional<Criterion> weakest(Map<Criterion, Double> recentAverages) {
        return TRAINABLE.stream()
                .filter(c -> recentAverages.get(c) != null && recentAverages.get(c) < STRONG_ENOUGH)
                .min(Comparator.comparingDouble(recentAverages::get));
    }

    public static Optional<Recommendation> recommend(List<LessonState> lessons, Map<Criterion, Double> recentAverages,
            LocalDate today) {
        List<LessonState> path = lessons.stream()
                .sorted(Comparator.comparingInt(LessonState::unitPosition).thenComparingInt(LessonState::position))
                .toList();

        Optional<LessonState> due = path.stream()
                .filter(l -> l.reviewAt() != null && !l.reviewAt().isAfter(today) && l.status() != Status.LOCKED)
                .findFirst();
        if (due.isPresent()) {
            return due.map(l -> new Recommendation(l.lessonId(), l.unitId(), Reason.REVIEW_DUE, null));
        }

        Optional<Criterion> weak = weakest(recentAverages);
        if (weak.isPresent()) {
            Optional<LessonState> pick = forCriterion(path, weak.get());
            if (pick.isPresent()) {
                return pick.map(l -> new Recommendation(l.lessonId(), l.unitId(), Reason.WEAK_CRITERION, weak.get()));
            }
        }

        return path.stream().filter(l -> l.status() == Status.OPEN).findFirst()
                .map(l -> new Recommendation(l.lessonId(), l.unitId(), Reason.NEXT_IN_PATH, null));
    }

    /** The next lesson of the unit that trains this criterion; empty when no unit does (camera). */
    static Optional<LessonState> forCriterion(List<LessonState> path, Criterion criterion) {
        return nextIn(path.stream().filter(l -> criterion.name().equals(l.focus())).toList());
    }

    /** First open lesson of the unit; when all are done, the one with the lowest best score. */
    static Optional<LessonState> nextIn(List<LessonState> unit) {
        Optional<LessonState> open = unit.stream().filter(l -> l.status() == Status.OPEN).findFirst();
        if (open.isPresent()) {
            return open;
        }
        return unit.stream().filter(l -> l.status() == Status.COMPLETED)
                .min(Comparator.comparingDouble(l -> l.bestScore() == null ? 0 : l.bestScore()));
    }
}
