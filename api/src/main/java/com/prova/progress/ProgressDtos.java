package com.prova.progress;

import com.prova.attempt.AttemptType;
import com.prova.progress.LessonRecommender.Reason;
import com.prova.progress.LessonRecommender.Status;
import com.prova.scoring.Criterion;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ProgressDtos {

    private ProgressDtos() {
    }

    public record LessonView(String id, String unitId, int position, String title, String kind, String instructions,
            String content, int maxSeconds, String reviewStatus, Status status, BigDecimal bestScore,
            LocalDate reviewAt) {
    }

    public record UnitView(String id, int position, String title, String description, String focus,
            String reviewStatus, int completedCount, List<LessonView> lessons) {
    }

    public record RecommendationView(String lessonId, String unitId, String title, Reason reason,
            Criterion criterion) {
    }

    /** One completed reading or interview attempt, for the per-criterion progress chart. */
    public record TrendPoint(UUID attemptId, AttemptType type, Instant completedAt, BigDecimal total,
            Map<Criterion, Double> criteria) {
    }

    public record ProgressView(int streak, boolean practicedToday, RecommendationView recommendation,
            List<String> reviewDue, List<TrendPoint> trend) {
    }
}
