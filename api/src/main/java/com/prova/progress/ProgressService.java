package com.prova.progress;

import com.prova.attempt.AttemptProperties;
import com.prova.attempt.AttemptType;
import com.prova.progress.LessonRecommender.LessonState;
import com.prova.progress.LessonRecommender.Status;
import com.prova.progress.ProgressDtos.LessonView;
import com.prova.progress.ProgressDtos.ProgressView;
import com.prova.progress.ProgressDtos.RecommendationView;
import com.prova.progress.ProgressDtos.TrendPoint;
import com.prova.progress.ProgressDtos.UnitView;
import com.prova.progress.SessionDtos.LessonLink;
import com.prova.scoring.Criterion;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class ProgressService {

    /** Criteria averages look at this many recent readings and interview answers. */
    static final int RECENT_ATTEMPTS = 5;
    static final int TREND_POINTS = 30;
    static final Duration STREAK_LOOKBACK = Duration.ofDays(400);

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final AttemptProperties attemptProperties;
    private final Clock clock;

    private record Row(LessonView view, int unitPosition, String focus) {
    }

    private record UnitRow(String id, int position, String title, String description, String focus,
            String reviewStatus) {
    }

    @Transactional(readOnly = true)
    public List<UnitView> units(UUID userId) {
        List<Row> rows = lessons(userId);
        List<UnitRow> units = jdbc.sql("""
                select id, position, title, description, focus, review_status from units order by position
                """).query((rs, i) -> new UnitRow(rs.getString(1), rs.getInt(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6))).list();
        List<UnitView> result = new ArrayList<>();
        for (UnitRow u : units) {
            List<LessonView> own = rows.stream().map(Row::view).filter(l -> l.unitId().equals(u.id())).toList();
            int done = (int) own.stream().filter(l -> l.status() == Status.COMPLETED).count();
            result.add(new UnitView(u.id(), u.position(), u.title(), u.description(), u.focus(), u.reviewStatus(),
                    done, own));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ProgressView progress(UUID userId) {
        LocalDate today = LocalDate.now(clock.withZone(attemptProperties.zone()));
        List<Row> rows = lessons(userId);
        List<LessonState> states = states(rows);
        List<TrendPoint> trend = trend(userId);
        Map<Criterion, Double> averages = recentAverages(trend);
        RecommendationView recommendation = LessonRecommender.recommend(states, averages, today)
                .map(r -> new RecommendationView(r.lessonId(), r.unitId(), titleOf(rows, r.lessonId()), r.reason(),
                        r.criterion()))
                .orElse(null);
        List<String> reviewDue = states.stream()
                .filter(s -> s.reviewAt() != null && !s.reviewAt().isAfter(today) && s.status() != Status.LOCKED)
                .map(LessonState::lessonId).toList();
        Set<LocalDate> days = practiceDays(userId);
        return new ProgressView(Streaks.current(days, today), days.contains(today), recommendation, reviewDue,
                trend);
    }

    /** The lesson to do next for one criterion, in path order. */
    @Transactional(readOnly = true)
    public Optional<LessonLink> lessonFor(UUID userId, Criterion criterion) {
        List<Row> rows = lessons(userId);
        return LessonRecommender.forCriterion(states(rows), criterion)
                .map(l -> new LessonLink(l.lessonId(), titleOf(rows, l.lessonId())));
    }

    private static List<LessonState> states(List<Row> rows) {
        return rows.stream().map(r -> new LessonState(r.view().id(), r.view().unitId(),
                r.unitPosition(), r.view().position(), r.focus(), r.view().status(),
                r.view().bestScore() == null ? null : r.view().bestScore().doubleValue(), r.view().reviewAt()))
                .toList();
    }

    private static String titleOf(List<Row> rows, String lessonId) {
        return rows.stream().filter(r -> r.view().id().equals(lessonId)).findFirst().map(r -> r.view().title())
                .orElse(null);
    }

    private List<Row> lessons(UUID userId) {
        return jdbc.sql("""
                select l.id, l.unit_id, l.position, l.title, l.kind, l.instructions, l.content, l.max_seconds,
                  l.review_status, u.position as unit_position, u.focus,
                  p.best_score, p.completed_at, p.review_at, prev.completed_at as prev_completed
                from lessons l
                join units u on u.id = l.unit_id
                left join lesson_progress p on p.lesson_id = l.id and p.user_id = :user
                left join lessons pl on pl.unit_id = l.unit_id and pl.position = l.position - 1
                left join lesson_progress prev on prev.lesson_id = pl.id and prev.user_id = :user
                order by u.position, l.position
                """).param("user", userId).query((rs, i) -> {
                    Status status = rs.getTimestamp("completed_at") != null ? Status.COMPLETED
                            : rs.getInt("position") == 1 || rs.getTimestamp("prev_completed") != null ? Status.OPEN
                            : Status.LOCKED;
                    Date reviewAt = rs.getDate("review_at");
                    LessonView view = new LessonView(rs.getString("id"), rs.getString("unit_id"),
                            rs.getInt("position"), rs.getString("title"), rs.getString("kind"),
                            rs.getString("instructions"), rs.getString("content"), rs.getInt("max_seconds"),
                            rs.getString("review_status"), status, rs.getBigDecimal("best_score"),
                            reviewAt == null ? null : reviewAt.toLocalDate());
                    return new Row(view, rs.getInt("unit_position"), rs.getString("focus"));
                }).list();
    }

    /** Oldest first, so the app can draw it left to right. */
    private List<TrendPoint> trend(UUID userId) {
        record Raw(UUID id, String type, Timestamp completedAt, BigDecimal total, String criteria) {
        }
        List<Raw> raw = jdbc.sql("""
                select a.id, a.type, a.completed_at, s.total, s.criteria::text
                from attempts a join attempt_scores s on s.attempt_id = a.id
                where a.user_id = :user and a.status = 'COMPLETED' and a.type in ('READING', 'INTERVIEW')
                order by a.completed_at desc, a.id desc
                limit :limit
                """).param("user", userId).param("limit", TREND_POINTS)
                .query((rs, i) -> new Raw(rs.getObject(1, UUID.class), rs.getString(2), rs.getTimestamp(3),
                        rs.getBigDecimal(4), rs.getString(5)))
                .list();
        List<TrendPoint> points = new ArrayList<>();
        for (int i = raw.size() - 1; i >= 0; i--) {
            Raw r = raw.get(i);
            points.add(new TrendPoint(r.id(), AttemptType.valueOf(r.type()), r.completedAt().toInstant(), r.total(),
                    criteria(r.criteria())));
        }
        return points;
    }

    private Map<Criterion, Double> criteria(String raw) {
        Map<Criterion, Double> map = new LinkedHashMap<>();
        if (raw == null) {
            return map;
        }
        for (JsonNode c : json.readTree(raw)) {
            JsonNode score = c.get("score");
            if (score != null && !score.isNull()) {
                map.put(Criterion.valueOf(c.get("criterion").asString()), score.asDouble());
            }
        }
        return map;
    }

    static Map<Criterion, Double> recentAverages(List<TrendPoint> trend) {
        Map<Criterion, double[]> sums = new EnumMap<>(Criterion.class);
        List<TrendPoint> recent = trend.subList(Math.max(0, trend.size() - RECENT_ATTEMPTS), trend.size());
        for (TrendPoint p : recent) {
            p.criteria().forEach((c, v) -> {
                double[] s = sums.computeIfAbsent(c, k -> new double[2]);
                s[0] += v;
                s[1]++;
            });
        }
        Map<Criterion, Double> averages = new EnumMap<>(Criterion.class);
        sums.forEach((c, s) -> averages.put(c, s[0] / s[1]));
        return averages;
    }

    private Set<LocalDate> practiceDays(UUID userId) {
        return new HashSet<>(jdbc.sql("""
                select distinct cast(completed_at at time zone :zone as date) from attempts
                where user_id = :user and status = 'COMPLETED' and completed_at >= :since
                """).param("zone", attemptProperties.zone().getId()).param("user", userId)
                .param("since", Timestamp.from(clock.instant().minus(STREAK_LOOKBACK)))
                .query((rs, i) -> rs.getDate(1).toLocalDate()).list());
    }
}
