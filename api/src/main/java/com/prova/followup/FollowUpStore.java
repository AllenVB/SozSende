package com.prova.followup;

import com.prova.attempt.AttemptStatus;
import com.prova.content.ContentService.QuestionDto;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class FollowUpStore {

    static final String REVIEW_STATUS = "USER_GENERATED";

    private final JdbcClient jdbc;

    /** {@code meanConfidence} is null when the recogniser reports none. */
    record Answer(String text, Double meanConfidence) {
    }

    record Asked(String text, String role, int difficulty, int depth) {
    }

    record Decision(String status, Instant createdAt, QuestionDto question) {
    }

    Optional<Answer> answer(UUID attemptId) {
        return jdbc.sql("""
                select t.text, (select avg((w ->> 'confidence')::float8) from jsonb_array_elements(t.words) w) as conf
                from transcripts t where t.attempt_id = :id
                """).param("id", attemptId)
                .query((rs, i) -> new Answer(rs.getString("text"), rs.getObject("conf", Double.class))).optional();
    }

    Asked asked(String questionId) {
        return jdbc.sql("select text, role, difficulty, follow_up_depth from questions where id = :id")
                .param("id", questionId)
                .query((rs, i) -> new Asked(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4))).single();
    }

    Optional<Decision> decision(UUID attemptId) {
        return jdbc.sql("""
                select f.status, f.created_at, q.id, q.role, q.difficulty, q.text, q.prep_seconds, q.review_status
                from follow_ups f left join questions q on q.id = f.question_id where f.attempt_id = :id
                """).param("id", attemptId)
                .query((rs, i) -> new Decision(rs.getString("status"), rs.getTimestamp("created_at").toInstant(),
                        rs.getString("id") == null ? null
                                : new QuestionDto(rs.getString("id"), rs.getString("role"), rs.getInt("difficulty"),
                                        rs.getString("text"), List.of(), rs.getInt("prep_seconds"),
                                        rs.getString("review_status"))))
                .optional();
    }

    /** True for exactly one caller per attempt. */
    boolean claim(UUID attemptId, String status, Instant now) {
        return jdbc.sql("""
                insert into follow_ups (attempt_id, status, created_at) values (:id, :status, :now)
                on conflict (attempt_id) do nothing
                """).param("id", attemptId).param("status", status).param("now", Timestamp.from(now)).update() == 1;
    }

    void close(UUID attemptId, String status) {
        jdbc.sql("update follow_ups set status = :status where attempt_id = :id")
                .param("status", status).param("id", attemptId).update();
    }

    @Transactional
    public QuestionDto save(UUID userId, UUID attemptId, Asked parent, String text, String status, Instant now) {
        String id = "f-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        jdbc.sql("""
                insert into questions (id, role, difficulty, text, expected_points, prep_seconds, review_status,
                  owner_user_id, source, follow_up_depth, created_at)
                values (:id, :role, :difficulty, :text, '[]'::jsonb, 0, :review, :owner, 'FOLLOW_UP', :depth, :now)
                """)
                .param("id", id).param("role", parent.role()).param("difficulty", parent.difficulty())
                .param("text", text).param("review", REVIEW_STATUS).param("owner", userId)
                .param("depth", parent.depth() + 1).param("now", Timestamp.from(now)).update();
        jdbc.sql("update follow_ups set status = :status, question_id = :question where attempt_id = :attempt")
                .param("status", status).param("question", id).param("attempt", attemptId).update();
        return new QuestionDto(id, parent.role(), parent.difficulty(), text, List.of(), 0, REVIEW_STATUS);
    }

    /**
     * A follow-up can quote the answer it came from, so once neither that answer nor an answer to the
     * follow-up exists any more, the question goes too.
     */
    public void deleteOrphans(UUID userId) {
        jdbc.sql("""
                delete from questions q where q.owner_user_id = :owner and q.source = 'FOLLOW_UP'
                  and not exists (select 1 from follow_ups f where f.question_id = q.id)
                  and not exists (select 1 from attempts a where a.question_id = q.id)
                """).param("owner", userId).update();
    }

    /** Whether this is a follow-up question that has no analysed (or queued) answer yet. */
    public boolean isUnanswered(UUID userId, String questionId, Collection<AttemptStatus> counted) {
        return jdbc.sql("""
                select exists (select 1 from questions q
                    where q.id = :question and q.owner_user_id = :user and q.source = 'FOLLOW_UP'
                      and not q.free_answer_deleted)
                  and not exists (select 1 from attempts a
                    where a.question_id = :question and a.user_id = :user and a.status in (:counted))
                """).param("question", questionId).param("user", userId).param("counted", names(counted))
                .query(Boolean.class).single();
    }

    /** First answers to follow-up questions since the given time; these do not use up the free plan. */
    public long freeAnswersSince(UUID userId, Instant from, Collection<AttemptStatus> counted) {
        return jdbc.sql("""
                select count(*) from (
                  select min(a.submitted_at) as first_answer from attempts a
                  join questions q on q.id = a.question_id and q.source = 'FOLLOW_UP'
                    and not q.free_answer_deleted
                  where a.user_id = :user and a.status in (:counted)
                  group by a.question_id) firsts
                where first_answer >= :from
                """).param("user", userId).param("counted", names(counted)).param("from", Timestamp.from(from))
                .query(Long.class).single();
    }

    /**
     * Call before deleting an answer. True when it is the free one: the question is marked so that neither the
     * remaining nor a new answer becomes free in its place.
     */
    public boolean releaseFreeAnswer(UUID attemptId, String questionId, Collection<AttemptStatus> counted) {
        return jdbc.sql("""
                update questions set free_answer_deleted = true
                where id = :question and source = 'FOLLOW_UP' and not free_answer_deleted
                  and :attempt = (select a.id from attempts a
                    where a.question_id = :question and a.status in (:counted)
                    order by a.submitted_at, a.id limit 1)
                """).param("question", questionId).param("attempt", attemptId).param("counted", names(counted))
                .update() == 1;
    }

    private static List<String> names(Collection<AttemptStatus> statuses) {
        return statuses.stream().map(Enum::name).toList();
    }
}
