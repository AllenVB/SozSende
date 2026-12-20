package com.prova.jobposting;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.consent.ConsentProperties;
import com.prova.consent.ConsentType;
import com.prova.support.ApiClient;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class JobPostingIT {

    static final String POSTING = "Yazılım geliştirici arıyoruz. Java ve Spring Boot ile servis geliştirecek, "
            + "PostgreSQL üzerinde çalışacak, kod incelemelerine katılacak ve ekip arkadaşlarıyla birlikte "
            + "ürünün sürekli teslimat hattını iyileştirecek bir arkadaş arıyoruz. Deneyim: en az iki yıl.";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    ConsentProperties consents;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
    }

    String guest(boolean jobConsent) {
        String token = api.guestToken();
        api.post(token, "/v1/consents", Map.of("type", "AUDIO_PROCESSING",
                "textVersion", consents.currentVersion(ConsentType.AUDIO_PROCESSING)));
        if (jobConsent) {
            api.post(token, "/v1/consents", Map.of("type", "JOB_POSTING",
                    "textVersion", consents.currentVersion(ConsentType.JOB_POSTING)));
        }
        return token;
    }

    @Test
    void shouldRequireTheJobPostingConsent() {
        String token = guest(false);

        ApiClient.Response r = api.post(token, "/v1/me/job-questions", Map.of("posting", POSTING));

        assertThat(r.status()).isEqualTo(403);
        assertThat(r.body().path("code").asString()).isEqualTo("CONSENT_REQUIRED");
    }

    @Test
    void shouldRejectTooShortPostings() {
        String token = guest(true);

        ApiClient.Response r = api.post(token, "/v1/me/job-questions", Map.of("posting", "çok kısa"));

        assertThat(r.status()).isEqualTo(400);
        assertThat(r.body().path("code").asString()).isEqualTo("JOB_POSTING_TOO_SHORT");
    }

    @Test
    void shouldCreateQuestionsOnlyTheOwnerCanSeeAndAnswer() {
        String owner = guest(true);
        String other = guest(true);

        ApiClient.Response created = api.post(owner, "/v1/me/job-questions", Map.of("posting", POSTING));

        assertThat(created.status()).isEqualTo(201);
        assertThat(created.body()).hasSize(5);
        String id = created.body().get(0).path("id").asString();
        assertThat(id).startsWith("u-");
        assertThat(api.get(owner, "/v1/me/job-questions").body()).hasSize(5);
        assertThat(texts(api.get(owner, "/v1/me/job-questions?latest=true").body()))
                .isEqualTo(texts(created.body()));
        assertThat(api.get(other, "/v1/me/job-questions").body()).isEmpty();
        assertThat(ids(api.get(owner, "/v1/questions").body())).doesNotContain(id);
        assertThat(attempt(owner, id, "k-owner").status()).isEqualTo(201);
        ApiClient.Response foreign = attempt(other, id, "k-other");
        assertThat(foreign.status()).isEqualTo(400);
        assertThat(foreign.body().path("code").asString()).isEqualTo("UNKNOWN_QUESTION");
    }

    @Test
    void shouldNotStoreThePostingText() {
        String token = guest(true);

        api.post(token, "/v1/me/job-questions", Map.of("posting", POSTING));

        Integer hits = jdbc.sql("select count(*) from questions where text like '%PostgreSQL üzerinde%'")
                .query(Integer.class).single();
        assertThat(hits).isZero();
    }

    @Test
    void shouldStopAfterTheDailyPostingLimit() {
        String token = guest(true);

        for (int i = 0; i < 3; i++) {
            assertThat(api.post(token, "/v1/me/job-questions", Map.of("posting", POSTING)).status()).isEqualTo(201);
        }
        ApiClient.Response fourth = api.post(token, "/v1/me/job-questions", Map.of("posting", POSTING));

        assertThat(fourth.status()).isEqualTo(429);
        assertThat(fourth.body().path("code").asString()).isEqualTo("JOB_POSTING_LIMIT");
    }

    @Test
    void shouldRemoveGeneratedQuestionsAndTheirAttemptsWithTheAccount() {
        String token = guest(true);
        String id = api.post(token, "/v1/me/job-questions", Map.of("posting", POSTING)).body().get(0).path("id")
                .asString();
        attempt(token, id, "k-del");

        ApiClient.Response deleted = api.delete(token, "/v1/me");

        assertThat(deleted.status()).isEqualTo(204);
        Integer left = jdbc.sql("select count(*) from questions where id = :id").param("id", id)
                .query(Integer.class).single();
        assertThat(left).isZero();
    }

    private ApiClient.Response attempt(String token, String questionId, String key) {
        return api.post(token, "/v1/attempts", Map.of("type", "INTERVIEW", "questionId", questionId,
                "idempotencyKey", key, "durationMs", 30_000));
    }

    private static java.util.List<String> texts(JsonNode list) {
        java.util.List<String> texts = new java.util.ArrayList<>();
        list.forEach(n -> texts.add(n.path("text").asString()));
        return texts;
    }

    private static java.util.List<String> ids(JsonNode list) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        list.forEach(n -> ids.add(n.path("id").asString()));
        return ids;
    }
}
