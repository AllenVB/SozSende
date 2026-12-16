package com.prova.progress;

import com.prova.analysis.AnalysisListener;
import com.prova.attempt.Attempt;
import com.prova.attempt.AttemptProperties;
import com.prova.attempt.AttemptType;
import com.prova.scoring.ScoreCard;
import com.prova.scoring.ScoringConfig;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * A lesson counts as passed at the pass score (70). A missed lesson is due again tomorrow; passing
 * clears the review date (SPEC 7).
 */
@Component
@RequiredArgsConstructor
public class LessonProgressListener implements AnalysisListener {

    private final JdbcClient jdbc;
    private final ScoringConfig scoring;
    private final AttemptProperties attemptProperties;
    private final Clock clock;

    @Override
    public void completed(Attempt attempt, ScoreCard card) {
        if (attempt.getType() != AttemptType.LESSON || card.total() == null) {
            return;
        }
        boolean passed = card.total().doubleValue() >= scoring.lessonPassScore();
        Timestamp now = Timestamp.from(clock.instant());
        LocalDate today = LocalDate.now(clock.withZone(attemptProperties.zone()));
        jdbc.sql("""
                insert into lesson_progress (user_id, lesson_id, best_score, completed_at, review_at, last_attempt_at)
                values (:user, :lesson, :score, cast(:completedAt as timestamptz), cast(:reviewAt as date), :now)
                on conflict (user_id, lesson_id) do update set
                  best_score = greatest(lesson_progress.best_score, excluded.best_score),
                  completed_at = coalesce(lesson_progress.completed_at, excluded.completed_at),
                  review_at = excluded.review_at,
                  last_attempt_at = excluded.last_attempt_at
                """)
                .param("user", attempt.getUserId())
                .param("lesson", attempt.getLessonId())
                .param("score", card.total())
                .param("completedAt", passed ? now : null, Types.TIMESTAMP)
                .param("reviewAt", passed ? null : Date.valueOf(today.plusDays(1)), Types.DATE)
                .param("now", now)
                .update();
    }
}
