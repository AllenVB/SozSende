package com.prova.progress;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.support.ApiClient;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class SessionReportIT {

    static final Instant START = Instant.parse("2026-12-20T09:00:00Z");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;
    String token;
    UUID user;
    UUID session;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
        token = api.guestToken();
        user = UUID.fromString(api.get(token, "/v1/me").body().get("id").asString());
        session = UUID.randomUUID();
    }

    UUID attempt(String questionId, String status, int minute) {
        UUID id = UUID.randomUUID();
        Timestamp at = Timestamp.from(START.plus(Duration.ofMinutes(minute)));
        jdbc.sql("""
                insert into attempts (id, user_id, type, question_id, session_id, status, idempotency_key, created_at,
                  completed_at)
                values (:id, :user, 'INTERVIEW', :question, :session, :status, :key, :at,
                  cast(:completed as timestamptz))
                """).param("id", id).param("user", user).param("question", questionId).param("session", session)
                .param("status", status).param("key", id.toString()).param("at", at)
                .param("completed", "COMPLETED".equals(status) ? at : null, Types.TIMESTAMP).update();
        return id;
    }

    UUID scored(String questionId, int minute, double total, double content, double fluency) {
        UUID id = attempt(questionId, "COMPLETED", minute);
        jdbc.sql("""
                insert into attempt_scores (attempt_id, total, criteria, scoring_version, priority_fix)
                values (:id, :total, cast(:criteria as jsonb), '2026.12-v1', cast(:fix as jsonb))
                """).param("id", id).param("total", total)
                .param("criteria", """
                        [{"criterion":"CONTENT","score":%s,"weight":35,"label":null},
                         {"criterion":"FLUENCY","score":%s,"weight":25,"label":null},
                         {"criterion":"CAMERA","score":null,"weight":15,"label":null}]
                        """.formatted(content, fluency))
                .param("fix", "{\"criterion\":\"FLUENCY\",\"code\":\"FILLER_WORDS\",\"params\":{\"count\":4}}")
                .update();
        return id;
    }

    JsonNode report() {
        return api.get(token, "/v1/sessions/" + session).body();
    }

    @Test
    void shouldSummariseAllAnswersOfOneProva() {
        UUID first = scored("q-hr-01", 0, 82, 90, 70);
        UUID second = scored("q-hr-02", 3, 61, 85, 30);

        JsonNode report = report();

        assertThat(report.get("averageTotal").asDouble()).isEqualTo(71.5);
        assertThat(report.get("pendingCount").asInt()).isZero();
        assertThat(report.get("beta").asBoolean()).isTrue();
        assertThat(report.get("answers")).hasSize(2);
        assertThat(report.get("answers").get(0).get("questionText").asString()).isEqualTo("Kendinden bahseder misin?");
        assertThat(report.get("bestAttemptId").asString()).isEqualTo(first.toString());
        assertThat(report.get("retryQuestionId").asString()).isEqualTo("q-hr-02");
        JsonNode weakness = report.get("weakness");
        assertThat(weakness.get("criterion").asString()).isEqualTo("FLUENCY");
        assertThat(weakness.get("belowPass").asInt()).isEqualTo(1);
        assertThat(weakness.get("measured").asInt()).isEqualTo(2);
        assertThat(weakness.get("lowestAttemptId").asString()).isEqualTo(second.toString());
        assertThat(weakness.get("fix").get("code").asString()).isEqualTo("FILLER_WORDS");
        assertThat(report.get("lesson").get("title").asString()).isNotBlank();
    }

    @Test
    void shouldLeaveOutAdviceAboutAnotherCriterion() {
        scored("q-hr-01", 0, 50, 20, 85);

        JsonNode weakness = report().get("weakness");

        assertThat(weakness.get("criterion").asString()).isEqualTo("CONTENT");
        assertThat(weakness.get("fix").isNull()).isTrue();
    }

    @Test
    void shouldCountAnswersStillBeingAnalysedAndHideUnsentOnes() {
        scored("q-hr-01", 0, 82, 90, 70);
        attempt("q-hr-02", "PROCESSING", 3);
        attempt("q-hr-03", "CREATED", 6);

        JsonNode report = report();

        assertThat(report.get("pendingCount").asInt()).isEqualTo(1);
        assertThat(report.get("answers")).hasSize(2);
        assertThat(report.get("answers").get(1).get("total").isNull()).isTrue();
        assertThat(report.get("bestAttemptId").isNull()).isTrue();
    }

    @Test
    void shouldUseTheLatestAnswerWhenAQuestionWasRepeated() {
        scored("q-hr-01", 0, 40, 40, 40);
        scored("q-hr-02", 3, 90, 95, 95);
        scored("q-hr-01", 6, 80, 80, 80);

        JsonNode report = report();

        assertThat(report.get("answers")).hasSize(2);
        assertThat(report.get("answers").get(0).get("questionId").asString()).isEqualTo("q-hr-01");
        assertThat(report.get("averageTotal").asDouble()).isEqualTo(85.0);
    }

    @Test
    void shouldHideAnotherUsersSession() {
        scored("q-hr-01", 0, 82, 90, 70);

        assertThat(api.get(api.guestToken(), "/v1/sessions/" + session).status()).isEqualTo(404);
        assertThat(api.get(token, "/v1/sessions/" + UUID.randomUUID()).status()).isEqualTo(404);
    }

    @Test
    void shouldListTheNewestScoreOfEachAnsweredBankQuestion() {
        scored("q-hr-01", 0, 40, 40, 40);
        scored("q-hr-01", 5, 80, 80, 80);
        attempt("q-hr-02", "FAILED", 6);
        jdbc.sql("""
                insert into questions (id, role, difficulty, text, expected_points, prep_seconds, review_status,
                  owner_user_id, source)
                values (:id, 'GENERAL_HR', 1, 'Özel soru?', '[]', 20, 'DRAFT', :user, 'JOB_POSTING')
                """).param("id", "own-" + user.toString().substring(0, 8)).param("user", user).update();
        scored("own-" + user.toString().substring(0, 8), 7, 50, 50, 50);

        JsonNode history = api.get(token, "/v1/me/question-history").body();

        assertThat(history).hasSize(1);
        assertThat(history.get(0).get("questionId").asString()).isEqualTo("q-hr-01");
        assertThat(history.get(0).get("lastTotal").asDouble()).isEqualTo(80.0);
        assertThat(Instant.parse(history.get(0).get("lastAnsweredAt").asString()))
                .isEqualTo(START.plus(Duration.ofMinutes(5)));
        assertThat(api.get(api.guestToken(), "/v1/me/question-history").body()).isEmpty();
    }
}
