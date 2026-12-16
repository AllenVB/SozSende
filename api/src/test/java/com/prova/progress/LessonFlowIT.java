package com.prova.progress;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.analysis.AnalysisWorker;
import com.prova.attempt.AttemptRepository;
import com.prova.consent.ConsentProperties;
import com.prova.support.ApiClient;
import com.prova.support.Flows;
import com.prova.support.InMemoryObjectStorage;
import com.prova.support.TestAudio;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class LessonFlowIT {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    InMemoryObjectStorage storage;

    @Autowired
    AnalysisWorker worker;

    @Autowired
    AttemptRepository attempts;

    @Autowired
    ConsentProperties consents;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;
    Flows flows;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
        flows = new Flows(api, storage, worker, attempts, consents);
        worker.drain();
    }

    String consentingGuest() {
        String token = api.guestToken();
        flows.consent(token);
        return token;
    }

    static JsonNode lesson(JsonNode units, String lessonId) {
        for (JsonNode u : units) {
            for (JsonNode l : u.get("lessons")) {
                if (l.get("id").asString().equals(lessonId)) {
                    return l;
                }
            }
        }
        throw new AssertionError("no lesson " + lessonId);
    }

    @Nested
    class Path {

        @Test
        void shouldListSixUnitsOfFiveWithFirstLessonOfEachUnitOpen() {
            JsonNode units = api.get(api.guestToken(), "/v1/units").body();

            assertThat(units).hasSize(6);
            assertThat(units.valueStream()).allSatisfy(u -> {
                assertThat(u.get("lessons")).hasSize(5);
                assertThat(u.get("lessons").get(0).get("status").asString()).isEqualTo("OPEN");
                assertThat(u.get("lessons").get(1).get("status").asString()).isEqualTo("LOCKED");
                assertThat(u.get("reviewStatus").asString()).isEqualTo("DRAFT");
            });
        }

        @Test
        void shouldRefuseLockedLesson() {
            Map<String, Object> body = new HashMap<>();
            body.put("type", "LESSON");
            body.put("lessonId", "u2-l3");
            body.put("idempotencyKey", UUID.randomUUID().toString());
            body.put("durationMs", 20_000);

            ApiClient.Response r = api.post(consentingGuest(), "/v1/attempts", body);

            assertThat(r.status()).isEqualTo(409);
            assertThat(r.body().get("code").asString()).isEqualTo("LESSON_LOCKED");
        }

        @Test
        void shouldCompleteReadingLessonAndOpenTheNextOne() {
            String token = consentingGuest();

            JsonNode detail = flows.completeAttempt(token, "LESSON", "lessonId", "u2-l1");
            JsonNode units = api.get(token, "/v1/units").body();

            assertThat(detail.get("attempt").get("status").asString()).isEqualTo("COMPLETED");
            assertThat(detail.get("result").get("total").asDouble()).isGreaterThanOrEqualTo(70);
            assertThat(lesson(units, "u2-l1").get("status").asString()).isEqualTo("COMPLETED");
            assertThat(lesson(units, "u2-l1").get("reviewAt").isNull()).isTrue();
            assertThat(lesson(units, "u2-l2").get("status").asString()).isEqualTo("OPEN");
            assertThat(units.get(1).get("completedCount").asInt()).isEqualTo(1);
        }
    }

    @Nested
    class SustainedVoice {

        @Test
        void shouldPassSteadyTwelveSecondVowel() {
            String token = consentingGuest();

            JsonNode detail = flows.completeAttempt(token, "LESSON", "lessonId", "u1-l1",
                    TestAudio.builder().silence(500).tone(14_000).silence(500).wav());

            JsonNode result = detail.get("result");
            assertThat(detail.get("attempt").get("status").asString()).isEqualTo("COMPLETED");
            assertThat(result.get("criteria").get(0).get("criterion").asString()).isEqualTo("VOICE");
            assertThat(result.get("total").asDouble()).isGreaterThanOrEqualTo(90);
        }

        @Test
        void shouldScheduleReviewTomorrowWhenVowelIsTooShort() {
            String token = consentingGuest();

            JsonNode detail = flows.completeAttempt(token, "LESSON", "lessonId", "u1-l1",
                    TestAudio.builder().silence(500).tone(4_000).silence(2_000).wav());
            JsonNode l = lesson(api.get(token, "/v1/units").body(), "u1-l1");

            assertThat(detail.get("result").get("total").asDouble()).isLessThan(70);
            assertThat(detail.get("result").get("priorityFix").get("code").asString()).isEqualTo("VOICE_SHORT");
            assertThat(l.get("status").asString()).isEqualTo("OPEN");
            assertThat(l.get("reviewAt").asString())
                    .isEqualTo(LocalDate.now(ZoneId.of("Europe/Istanbul")).plusDays(1).toString());
        }
    }

    @Nested
    class Progress {

        UUID userId(String token) {
            return UUID.fromString(api.get(token, "/v1/me").body().get("id").asString());
        }

        /** A scored interview answer stored directly, with the given content and clarity sub-scores. */
        void scoredInterview(UUID user, double content, double clarity, Instant completedAt) {
            UUID id = UUID.randomUUID();
            jdbc.sql("""
                    insert into attempts (id, user_id, type, question_id, status, idempotency_key, created_at,
                      completed_at)
                    values (:id, :user, 'INTERVIEW', 'q-hr-01', 'COMPLETED', :key, :at, :at)
                    """).param("id", id).param("user", user).param("key", id.toString())
                    .param("at", Timestamp.from(completedAt)).update();
            String criteria = """
                    [{"criterion":"CONTENT","score":%s,"weight":35,"label":null},
                     {"criterion":"CLARITY","score":%s,"weight":15,"label":null},
                     {"criterion":"CAMERA","score":null,"weight":15,"label":null}]
                    """.formatted(content, clarity);
            jdbc.sql("""
                    insert into attempt_scores (attempt_id, total, criteria, scoring_version)
                    values (:id, 60, cast(:criteria as jsonb), '2026.12-v1')
                    """).param("id", id).param("criteria", criteria).update();
        }

        @Test
        void shouldRecommendInterviewUnitWhenContentWasLowInInterviews() {
            String token = api.guestToken();
            UUID user = userId(token);
            scoredInterview(user, 35, 85, Instant.now().minus(Duration.ofHours(2)));
            scoredInterview(user, 45, 80, Instant.now().minus(Duration.ofHours(1)));

            JsonNode progress = api.get(token, "/v1/progress").body();

            JsonNode rec = progress.get("recommendation");
            assertThat(rec.get("unitId").asString()).isEqualTo("u6");
            assertThat(rec.get("lessonId").asString()).isEqualTo("u6-l1");
            assertThat(rec.get("reason").asString()).isEqualTo("WEAK_CRITERION");
            assertThat(rec.get("criterion").asString()).isEqualTo("CONTENT");
            assertThat(rec.get("title").asString()).isNotBlank();
            assertThat(progress.get("trend")).hasSize(2);
            assertThat(progress.get("trend").get(0).get("criteria").get("CONTENT").asDouble()).isEqualTo(35.0);
        }

        @Test
        void shouldRecommendClarityUnitWhenClarityIsLowest() {
            String token = api.guestToken();
            scoredInterview(userId(token), 80, 40, Instant.now().minus(Duration.ofMinutes(5)));

            JsonNode rec = api.get(token, "/v1/progress").body().get("recommendation");

            assertThat(rec.get("unitId").asString()).isEqualTo("u2");
        }

        @Test
        void shouldStartPathAndHaveNoStreakForNewUser() {
            JsonNode progress = api.get(api.guestToken(), "/v1/progress").body();

            assertThat(progress.get("recommendation").get("lessonId").asString()).isEqualTo("u1-l1");
            assertThat(progress.get("recommendation").get("reason").asString()).isEqualTo("NEXT_IN_PATH");
            assertThat(progress.get("streak").asInt()).isZero();
            assertThat(progress.get("practicedToday").asBoolean()).isFalse();
        }

        @Test
        void shouldCountStreakOverConsecutiveDays() {
            String token = api.guestToken();
            UUID user = userId(token);
            scoredInterview(user, 70, 70, Instant.now());
            scoredInterview(user, 70, 70, Instant.now().minus(Duration.ofDays(1)));
            scoredInterview(user, 70, 70, Instant.now().minus(Duration.ofDays(2)));

            JsonNode progress = api.get(token, "/v1/progress").body();

            assertThat(progress.get("streak").asInt()).isEqualTo(3);
            assertThat(progress.get("practicedToday").asBoolean()).isTrue();
        }
    }
}
