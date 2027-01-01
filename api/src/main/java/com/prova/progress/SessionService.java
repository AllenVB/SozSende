package com.prova.progress;

import com.prova.attempt.AttemptProperties;
import com.prova.attempt.AttemptStatus;
import com.prova.common.ApiException;
import com.prova.progress.SessionDtos.AnswerView;
import com.prova.progress.SessionDtos.LessonLink;
import com.prova.progress.SessionDtos.QuestionHistoryItem;
import com.prova.progress.SessionDtos.SessionReport;
import com.prova.progress.SessionDtos.WeaknessView;
import com.prova.progress.SessionReview.Measured;
import com.prova.progress.SessionReview.ScoredAnswer;
import com.prova.progress.SessionReview.Weakness;
import com.prova.scoring.Criterion;
import com.prova.scoring.ScoringConfig;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The report over all answers of one prova, and which bank questions were answered before. */
@Service
@RequiredArgsConstructor
public class SessionService {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final ScoringConfig scoring;
    private final AttemptProperties attemptProperties;
    private final ProgressService progress;

    private record Row(AnswerView view, Instant createdAt, String criteria, String priorityFix) {
    }

    @Transactional(readOnly = true)
    public SessionReport report(UUID userId, UUID sessionId) {
        // Another user's session has no rows here, so it is reported as missing.
        List<Row> rows = latestPerQuestion(userId, sessionId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("Session");
        }
        List<ScoredAnswer> scored = rows.stream().filter(r -> r.view().total() != null)
                .map(r -> new ScoredAnswer(r.view().attemptId(), r.view().questionId(), r.view().followUp(),
                        r.view().total(), measured(r.criteria())))
                .toList();
        int pending = (int) rows.stream().map(r -> r.view().status())
                .filter(s -> s == AttemptStatus.UPLOADED || s == AttemptStatus.PROCESSING).count();
        Weakness weakness = SessionReview.weakness(scored, scoring.lessonPassScore()).orElse(null);
        LessonLink lesson = weakness == null ? null
                : progress.lessonFor(userId, weakness.criterion()).orElse(null);
        return new SessionReport(sessionId, rows.getFirst().createdAt(), attemptProperties.scoresBeta(), pending,
                SessionReview.average(scored).orElse(null), rows.stream().map(Row::view).toList(),
                weakness == null ? null : view(weakness, rows), lesson,
                SessionReview.best(scored).map(ScoredAnswer::attemptId).orElse(null),
                SessionReview.retry(scored, scoring.lessonPassScore()).map(ScoredAnswer::questionId).orElse(null));
    }

    @Transactional(readOnly = true)
    public List<QuestionHistoryItem> questionHistory(UUID userId) {
        return jdbc.sql("""
                select distinct on (a.question_id) a.question_id, s.total, a.completed_at
                from attempts a
                join attempt_scores s on s.attempt_id = a.id
                join questions q on q.id = a.question_id
                where a.user_id = :user and a.type = 'INTERVIEW' and a.status = 'COMPLETED'
                  and q.owner_user_id is null
                order by a.question_id, a.completed_at desc, a.id desc
                """).param("user", userId)
                .query((rs, i) -> new QuestionHistoryItem(rs.getString(1), rs.getBigDecimal(2),
                        rs.getTimestamp(3).toInstant()))
                .list();
    }

    /** In the order the questions came up; answering one again in the same prova replaces its answer. */
    private List<Row> latestPerQuestion(UUID userId, UUID sessionId) {
        Map<String, Row> byQuestion = new LinkedHashMap<>();
        jdbc.sql("""
                select a.id, a.question_id, q.text, q.follow_up_depth, a.status, a.failure_reason, a.created_at,
                  s.total, s.criteria::text as criteria, s.priority_fix::text as priority_fix
                from attempts a
                join questions q on q.id = a.question_id
                left join attempt_scores s on s.attempt_id = a.id and a.status = 'COMPLETED'
                where a.user_id = :user and a.session_id = :session and a.type = 'INTERVIEW'
                  and a.status <> 'CREATED'
                order by a.created_at, a.id
                """).param("user", userId).param("session", sessionId)
                .query((rs, i) -> new Row(
                        new AnswerView(rs.getObject("id", UUID.class), rs.getString("question_id"),
                                rs.getString("text"), rs.getInt("follow_up_depth") > 0,
                                AttemptStatus.valueOf(rs.getString("status")), rs.getString("failure_reason"),
                                rs.getBigDecimal("total")),
                        rs.getTimestamp("created_at").toInstant(), rs.getString("criteria"),
                        rs.getString("priority_fix")))
                .list().forEach(r -> byQuestion.put(r.view().questionId(), r));
        return List.copyOf(byQuestion.values());
    }

    private WeaknessView view(Weakness w, List<Row> rows) {
        JsonNode fix = rows.stream().filter(r -> r.view().attemptId().equals(w.lowestAttemptId()))
                .map(Row::priorityFix).filter(raw -> raw != null).map(json::readTree)
                .filter(node -> node.hasNonNull("criterion")
                        && w.criterion().name().equals(node.get("criterion").asString()))
                .findFirst().orElse(null);
        return new WeaknessView(w.criterion(), w.average(), w.belowPass(), w.measured(), w.lowestAttemptId(), fix);
    }

    private List<Measured> measured(String raw) {
        List<Measured> list = new ArrayList<>();
        for (JsonNode c : json.readTree(raw)) {
            if (c.hasNonNull("score")) {
                list.add(new Measured(Criterion.valueOf(c.get("criterion").asString()), c.get("score").asDouble(),
                        c.get("weight").asInt()));
            }
        }
        return list;
    }
}
