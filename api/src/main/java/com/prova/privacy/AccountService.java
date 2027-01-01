package com.prova.privacy;

import com.prova.auth.Hashing;
import com.prova.common.ApiException;
import com.prova.consent.ConsentService;
import com.prova.content.Role;
import com.prova.storage.ObjectStorage;
import com.prova.user.ExperienceLevel;
import com.prova.user.Profile;
import com.prova.user.ProfileRepository;
import com.prova.user.User;
import com.prova.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** The user's own account: profile, export and deletion (SPEC 8). */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountService {

    private final UserRepository users;
    private final ProfileRepository profiles;
    private final ConsentService consents;
    private final ObjectStorage storage;
    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;

    public record ProfileView(Role targetRole, ExperienceLevel experienceLevel, LocalDate interviewDate,
            LocalTime dailyReminder) {

        static ProfileView of(Profile p) {
            return p == null ? null : new ProfileView(p.getTargetRole(), p.getExperienceLevel(),
                    p.getInterviewDate(), p.getDailyReminder());
        }
    }

    public record Me(UUID id, boolean guest, String email, boolean appleLinked, ProfileView profile,
            List<ConsentService.ConsentView> consents) {
    }

    @Transactional(readOnly = true)
    public Me me(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        return new Me(user.getId(), user.isGuest(), user.getEmail(), user.getAppleSub() != null,
                ProfileView.of(profiles.findById(userId).orElse(null)), consents.history(userId));
    }

    @Transactional
    public ProfileView updateProfile(UUID userId, ProfileView update) {
        Instant now = clock.instant();
        Profile profile = profiles.findById(userId).orElseGet(() -> profiles.save(Profile.empty(userId, now)));
        profile.update(update.targetRole(), update.experienceLevel(), update.interviewDate(), update.dailyReminder(),
                now);
        return ProfileView.of(profile);
    }

    /** The linked Apple ID's subject, or null; read before deletion to revoke Apple's authorization. */
    @Transactional(readOnly = true)
    public String appleSubject(UUID userId) {
        return users.findById(userId).orElseThrow(() -> ApiException.notFound("User")).getAppleSub();
    }

    /**
     * Deletes recordings first, then every row of the user (all tables cascade from users). If storage
     * fails nothing is deleted from the database, so the user can simply try again.
     */
    @Transactional
    public void delete(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        List<String> keys = jdbc.sql("select audio_key from attempts where user_id = :id and audio_key is not null")
                .param("id", userId).query(String.class).list();
        keys.forEach(storage::delete);
        int stray = storage.deletePrefix("u/" + userId + "/");
        if (user.getEmail() != null) {
            jdbc.sql("delete from email_codes where email_hash = :hash")
                    .param("hash", Hashing.sha256(user.getEmail().toLowerCase(Locale.ROOT))).update();
        }
        users.delete(user);
        log.info("Account {} deleted ({} recordings, {} other objects)", userId, keys.size(), stray);
    }

    /**
     * "Kayıtlarımı sil" (SPEC 6, 8): removes every raw recording of finished attempts; scores and transcripts
     * stay. Recordings still waiting for analysis are kept so that analysis can finish.
     */
    @Transactional
    public int deleteRecordings(UUID userId) {
        List<String> keys = jdbc.sql("""
                select audio_key from attempts
                where user_id = :id and audio_key is not null and status in ('COMPLETED', 'INSUFFICIENT_AUDIO', 'FAILED')
                """).param("id", userId).query(String.class).list();
        keys.forEach(storage::delete);
        jdbc.sql("""
                update attempts set audio_key = null
                where user_id = :id and audio_key is not null and status in ('COMPLETED', 'INSUFFICIENT_AUDIO', 'FAILED')
                """).param("id", userId).update();
        log.info("Account {}: {} recordings deleted on request", userId, keys.size());
        return keys.size();
    }

    /** Everything stored about the user except raw audio, as one JSON document. */
    @Transactional(readOnly = true)
    public byte[] export(UUID userId) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("exportedAt", clock.instant().toString());
        out.put("account", me(userId));
        out.put("attempts", jdbc.sql("""
                select a.id, a.type, a.status, a.question_id, a.reading_text_id, a.lesson_id, a.duration_ms,
                  a.failure_reason, a.created_at, a.completed_at, t.text as transcript, s.total,
                  s.criteria::text as criteria, s.scoring_version, e.result::text as evaluation
                from attempts a
                left join transcripts t on t.attempt_id = a.id
                left join attempt_scores s on s.attempt_id = a.id
                left join content_evaluations e on e.attempt_id = a.id
                where a.user_id = :id order by a.created_at
                """).param("id", userId).query((rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getObject("id", UUID.class));
                    row.put("type", rs.getString("type"));
                    row.put("status", rs.getString("status"));
                    row.put("questionId", rs.getString("question_id"));
                    row.put("readingTextId", rs.getString("reading_text_id"));
                    row.put("lessonId", rs.getString("lesson_id"));
                    row.put("durationMs", rs.getObject("duration_ms"));
                    row.put("failureReason", rs.getString("failure_reason"));
                    row.put("createdAt", String.valueOf(rs.getTimestamp("created_at").toInstant()));
                    row.put("transcript", rs.getString("transcript"));
                    row.put("total", rs.getBigDecimal("total"));
                    row.put("criteria", tree(rs.getString("criteria")));
                    row.put("scoringVersion", rs.getString("scoring_version"));
                    row.put("evaluation", tree(rs.getString("evaluation")));
                    return row;
                }).list());
        // Written for this user from their own posting, CV or answers.
        out.put("ownQuestions", jdbc.sql("""
                select id, source, text, expected_points::text as points, created_at from questions
                where owner_user_id = :id order by created_at, position
                """).param("id", userId).query((rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getString("id"));
                    row.put("source", rs.getString("source"));
                    row.put("text", rs.getString("text"));
                    row.put("expectedPoints", tree(rs.getString("points")));
                    row.put("createdAt", rs.getTimestamp("created_at").toInstant().toString());
                    return row;
                }).list());
        out.put("lessonProgress", jdbc.sql("""
                select lesson_id, best_score, completed_at, review_at from lesson_progress where user_id = :id
                """).param("id", userId).query((rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("lessonId", rs.getString(1));
                    row.put("bestScore", rs.getBigDecimal(2));
                    row.put("completedAt", rs.getTimestamp(3) == null ? null : rs.getTimestamp(3).toInstant().toString());
                    row.put("reviewAt", rs.getObject(4) == null ? null : rs.getObject(4).toString());
                    return row;
                }).list());
        out.put("deletedUsage", jdbc.sql("""
                select day, analyses, free_follow_ups from deleted_usage where user_id = :id order by day
                """).param("id", userId).query((rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("day", rs.getString(1));
                    row.put("analyses", rs.getInt(2));
                    row.put("freeFollowUps", rs.getInt(3));
                    return row;
                }).list());
        out.put("subscription", jdbc.sql("select plan, status, expires_at from subscriptions where user_id = :id")
                .param("id", userId).query((rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("plan", rs.getString(1));
                    row.put("status", rs.getString(2));
                    row.put("expiresAt", rs.getTimestamp(3) == null ? null : rs.getTimestamp(3).toInstant().toString());
                    return row;
                }).optional().orElse(null));
        return json.writerWithDefaultPrettyPrinter().writeValueAsBytes(out);
    }

    private Object tree(String raw) {
        return raw == null ? null : json.readTree(raw);
    }
}
