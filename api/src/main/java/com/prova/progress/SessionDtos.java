package com.prova.progress;

import com.prova.attempt.AttemptStatus;
import com.prova.scoring.Criterion;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public final class SessionDtos {

    private SessionDtos() {
    }

    public record AnswerView(UUID attemptId, String questionId, String questionText, boolean followUp,
            AttemptStatus status, String failureReason, BigDecimal total) {
    }

    /** {@code fix} is the lowest answer's own advice when it is about this criterion, otherwise null. */
    public record WeaknessView(Criterion criterion, BigDecimal average, int belowPass, int measured,
            UUID lowestAttemptId, JsonNode fix) {
    }

    public record LessonLink(String lessonId, String title) {
    }

    /** {@code pendingCount} answers are still being analysed, so the rest of the report may change. */
    public record SessionReport(UUID sessionId, Instant startedAt, boolean beta, int pendingCount,
            BigDecimal averageTotal, List<AnswerView> answers, WeaknessView weakness, LessonLink lesson,
            UUID bestAttemptId, String retryQuestionId) {
    }

    /** The newest scored answer to one question of the public bank. */
    public record QuestionHistoryItem(String questionId, BigDecimal lastTotal, Instant lastAnsweredAt) {
    }
}
