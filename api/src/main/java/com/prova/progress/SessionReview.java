package com.prova.progress;

import com.prova.scoring.Criterion;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Looks at the scored answers of one prova together. Pure: callers load the data. */
public final class SessionReview {

    public record Measured(Criterion criterion, double score, int weight) {
    }

    public record ScoredAnswer(UUID attemptId, String questionId, boolean followUp, BigDecimal total,
            List<Measured> criteria) {
    }

    /** {@code lowestAttemptId} is the answer that lost the most on this criterion. */
    public record Weakness(Criterion criterion, BigDecimal average, int belowPass, int measured,
            UUID lowestAttemptId) {
    }

    private SessionReview() {
    }

    public static Optional<BigDecimal> average(List<ScoredAnswer> answers) {
        if (answers.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal sum = answers.stream().map(ScoredAnswer::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        return Optional.of(sum.divide(BigDecimal.valueOf(answers.size()), 1, RoundingMode.HALF_UP));
    }

    /** Same rule as the single-answer fix (SPEC 5): the largest (100 - score) x weight, on the averages. */
    public static Optional<Weakness> weakness(List<ScoredAnswer> answers, double passScore) {
        Map<Criterion, Tally> tallies = new EnumMap<>(Criterion.class);
        for (ScoredAnswer a : answers) {
            for (Measured m : a.criteria()) {
                tallies.computeIfAbsent(m.criterion(), c -> new Tally()).add(a.attemptId(), m, passScore);
            }
        }
        return tallies.entrySet().stream()
                .filter(e -> e.getValue().average() < LessonRecommender.STRONG_ENOUGH)
                .max(Comparator.comparingDouble(e -> e.getValue().loss()))
                .map(e -> new Weakness(e.getKey(),
                        BigDecimal.valueOf(e.getValue().average()).setScale(1, RoundingMode.HALF_UP),
                        e.getValue().belowPass, e.getValue().count, e.getValue().lowest));
    }

    /** The highest total; there is no "best" among fewer than two. */
    public static Optional<ScoredAnswer> best(List<ScoredAnswer> answers) {
        return answers.size() < 2 ? Optional.empty() : answers.stream().max(Comparator.comparing(ScoredAnswer::total));
    }

    /** The lowest main question under the pass score; a follow-up makes no sense without its first answer. */
    public static Optional<ScoredAnswer> retry(List<ScoredAnswer> answers, double passScore) {
        return answers.stream().filter(a -> !a.followUp() && a.total().doubleValue() < passScore)
                .min(Comparator.comparing(ScoredAnswer::total));
    }

    private static final class Tally {

        private double sum;
        private double weightSum;
        private int count;
        private int belowPass;
        private double lowestScore = Double.MAX_VALUE;
        private UUID lowest;

        void add(UUID attemptId, Measured m, double passScore) {
            sum += m.score();
            weightSum += m.weight();
            count++;
            if (m.score() < passScore) {
                belowPass++;
            }
            if (m.score() < lowestScore) {
                lowestScore = m.score();
                lowest = attemptId;
            }
        }

        double average() {
            return sum / count;
        }

        double loss() {
            return (100 - average()) * (weightSum / count);
        }
    }
}
