package com.prova.jobposting;

import com.prova.common.ApiException;
import com.prova.consent.ConsentService;
import com.prova.content.ContentService.QuestionDto;
import com.prova.evaluation.ClaudeGateway;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Generates and stores per-user interview questions from a pasted job posting or CV. The Claude call runs outside
 * any transaction, the text is only held in memory, and only the class names of failures are logged.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JobPostingService {

    static final int MIN_QUESTION_CHARS = 15;
    static final int MAX_QUESTION_CHARS = 300;
    static final int MAX_POINTS = 4;
    static final int MAX_POINT_CHARS = 80;
    static final int PREP_SECONDS = 20;
    static final String REVIEW_STATUS = "USER_GENERATED";
    private static final int LIST_LIMIT = 30;

    private final JobQuestionGenerator generator;
    private final ConsentService consents;
    private final JobPostingProperties properties;
    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;

    public List<QuestionDto> create(UUID userId, QuestionSource source, String pasted, String role) {
        consents.requireActive(userId, source.consent());
        String text = pasted == null ? "" : pasted.strip();
        if (text.length() < properties.minChars()) {
            throw ApiException.badRequest(source.code("TOO_SHORT"), "Pasted text is too short");
        }
        if (text.length() > properties.maxChars()) {
            throw ApiException.badRequest(source.code("TOO_LONG"), "Pasted text is too long");
        }
        Instant now = clock.instant();
        int used = countSince(userId, source, now.minus(Duration.ofHours(24)));
        if (used >= properties.postingsPerDay()) {
            throw ApiException.tooManyRequests(source.code("LIMIT"), "Daily limit reached");
        }
        List<JobQuestionGenerator.GeneratedQuestion> raw;
        try {
            raw = generator.generate(source, source == QuestionSource.CV ? PersonalDetails.remove(text) : text);
        } catch (ClaudeGateway.UnavailableException e) {
            log.warn("Job question generation unavailable");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "JOB_QUESTIONS_UNAVAILABLE",
                    "Question generation is unavailable right now");
        }
        List<JobQuestionGenerator.GeneratedQuestion> clean = sanitize(raw, role);
        if (clean.size() < 3) {
            log.warn("Job question generation returned {} usable questions", clean.size());
            throw new ApiException(HttpStatus.BAD_GATEWAY, source.failedCode(),
                    "Could not generate usable questions");
        }
        UUID batch = UUID.randomUUID();
        List<QuestionDto> created = new ArrayList<>();
        short position = 0;
        for (JobQuestionGenerator.GeneratedQuestion q : clean) {
            String id = "u-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
            jdbc.sql("""
                    insert into questions (id, role, difficulty, text, expected_points, prep_seconds, review_status,
                      owner_user_id, source, batch_id, position, created_at)
                    values (:id, :role, 2, :text, cast(:points as jsonb), :prep, :status, :owner, :source, :batch,
                      :position, :now)
                    """)
                    .param("id", id).param("role", role).param("text", q.text())
                    .param("points", json.writeValueAsString(q.expectedPoints())).param("prep", PREP_SECONDS)
                    .param("status", REVIEW_STATUS).param("owner", userId).param("source", source.name())
                    .param("batch", batch).param("position", position++)
                    .param("now", java.sql.Timestamp.from(now)).update();
            created.add(new QuestionDto(id, role, 2, q.text(), q.expectedPoints(), PREP_SECONDS, REVIEW_STATUS));
        }
        return created;
    }

    /** Newest pasted text first, each one's questions in the order they were generated (easy to hard). */
    public List<QuestionDto> list(UUID userId, QuestionSource source, boolean latestOnly) {
        return jdbc.sql("""
                select id, role, difficulty, text, expected_points::text as points, prep_seconds, review_status
                from questions q where owner_user_id = :owner and source = :source
                  and (not :latestOnly or batch_id = (select batch_id from questions
                       where owner_user_id = :owner and source = :source order by created_at desc limit 1))
                order by created_at desc, position limit :limit
                """).param("owner", userId).param("source", source.name())
                .param("latestOnly", latestOnly).param("limit", LIST_LIMIT)
                .query((rs, i) -> new QuestionDto(rs.getString("id"), rs.getString("role"), rs.getInt("difficulty"),
                        rs.getString("text"), json.readValue(rs.getString("points"),
                                new tools.jackson.core.type.TypeReference<List<String>>() { }),
                        rs.getInt("prep_seconds"), rs.getString("review_status")))
                .list();
    }

    private int countSince(UUID userId, QuestionSource source, Instant since) {
        return jdbc.sql("select count(distinct batch_id) from questions where owner_user_id = :owner and source = :source "
                + "and created_at >= :since")
                .param("owner", userId).param("source", source.name())
                .param("since", java.sql.Timestamp.from(since)).query(Integer.class).single();
    }

    /** Model output is untrusted: trims, bounds, de-duplicates and keeps only question-shaped lines. */
    List<JobQuestionGenerator.GeneratedQuestion> sanitize(List<JobQuestionGenerator.GeneratedQuestion> raw,
            String role) {
        List<JobQuestionGenerator.GeneratedQuestion> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (JobQuestionGenerator.GeneratedQuestion q : raw == null ? List.<JobQuestionGenerator.GeneratedQuestion>of() : raw) {
            String text = q.text() == null ? "" : q.text().strip().replaceAll("\\s+", " ");
            if (text.length() < MIN_QUESTION_CHARS || text.length() > MAX_QUESTION_CHARS || !text.endsWith("?")
                    || PersonalDetails.present(text)
                    || !seen.add(text.toLowerCase(java.util.Locale.forLanguageTag("tr")))) {
                continue;
            }
            List<String> points = (q.expectedPoints() == null ? List.<String>of() : q.expectedPoints()).stream()
                    .filter(p -> p != null && !p.isBlank()).map(p -> p.strip().replaceAll("\\s+", " "))
                    .filter(p -> p.length() <= MAX_POINT_CHARS && !PersonalDetails.present(p)).limit(MAX_POINTS).toList();
            out.add(new JobQuestionGenerator.GeneratedQuestion(text, points));
            if (out.size() == properties.questionsPerPosting()) {
                break;
            }
        }
        return out;
    }
}
