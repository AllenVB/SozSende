package com.prova.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.analysis.AnalysisWorker;
import com.prova.attempt.AttemptRepository;
import com.prova.consent.ConsentProperties;
import com.prova.support.ApiClient;
import com.prova.support.Flows;
import com.prova.support.InMemoryObjectStorage;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class AccountIT {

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

    @Test
    void shouldStoreWholeProfileAndShowItOnMe() {
        String token = api.guestToken();
        Map<String, Object> profile = new HashMap<>();
        profile.put("targetRole", "SOFTWARE");
        profile.put("experienceLevel", "JUNIOR");
        profile.put("interviewDate", "2027-01-20");
        profile.put("dailyReminder", "19:30:00");

        ApiClient.Response saved = api.patch(token, "/v1/me/profile", profile);
        profile.put("interviewDate", null);
        api.patch(token, "/v1/me/profile", profile);
        JsonNode me = api.get(token, "/v1/me").body();

        assertThat(saved.status()).isEqualTo(200);
        assertThat(saved.body().get("interviewDate").asString()).isEqualTo("2027-01-20");
        assertThat(me.get("profile").get("targetRole").asString()).isEqualTo("SOFTWARE");
        assertThat(me.get("profile").get("interviewDate").isNull()).isTrue();
    }

    @Test
    void shouldRejectUnknownRole() {
        assertThat(api.patch(api.guestToken(), "/v1/me/profile", Map.of("targetRole", "ASTRONAUT")).status())
                .isEqualTo(400);
    }

    @Test
    void shouldExportTranscriptsAndScores() {
        String token = api.guestToken();
        flows.consent(token);
        flows.completeAttempt(token, "READING", "readingTextId", "rt-2-01");

        ApiClient.Response export = api.get(token, "/v1/me/export");

        assertThat(export.status()).isEqualTo(200);
        assertThat(export.body().get("attempts")).hasSize(1);
        assertThat(export.body().get("attempts").get(0).get("transcript").asString()).isNotBlank();
        assertThat(export.body().get("account").get("consents")).hasSize(1);
    }

    @Test
    void shouldDeleteAllRowsAndRecordingsWhenAccountIsDeleted() {
        JsonNode guest = api.guest();
        String token = guest.get("accessToken").asString();
        UUID userId = UUID.fromString(guest.get("userId").asString());
        flows.consent(token);
        String attemptId = flows.completeAttempt(token, "READING", "readingTextId", "rt-1-03").get("attempt")
                .get("id").asString();
        String key = attempts.findById(UUID.fromString(attemptId)).orElseThrow().getAudioKey();
        storage.put("u/" + userId + "/stray.m4a", new byte[] {1});

        ApiClient.Response deleted = api.delete(token, "/v1/me");

        assertThat(deleted.status()).isEqualTo(204);
        assertThat(storage.contains(key)).isFalse();
        assertThat(storage.contains("u/" + userId + "/stray.m4a")).isFalse();
        for (String table : new String[] {"users", "consents", "refresh_tokens", "profiles"}) {
            String column = table.equals("users") ? "id" : "user_id";
            assertThat(jdbc.sql("select count(*) from " + table + " where " + column + " = :id").param("id", userId)
                    .query(Long.class).single()).as(table).isZero();
        }
        assertThat(jdbc.sql("select count(*) from transcripts where attempt_id = :id")
                .param("id", UUID.fromString(attemptId)).query(Long.class).single()).isZero();
        ApiClient.Response after = api.get(token, "/v1/me");
        assertThat(after.status()).isEqualTo(401);
        assertThat(after.body().get("code").asString()).isEqualTo("ACCOUNT_DELETED");
    }

    @Test
    void shouldDeleteRecordingsButKeepScoresWhenAskedToDeleteRecordings() {
        String token = api.guestToken();
        flows.consent(token);
        JsonNode detail = flows.completeAttempt(token, "READING", "readingTextId", "rt-1-04");
        UUID attemptId = UUID.fromString(detail.get("attempt").get("id").asString());
        String key = attempts.findById(attemptId).orElseThrow().getAudioKey();

        ApiClient.Response r = api.delete(token, "/v1/me/recordings");
        JsonNode after = api.get(token, "/v1/attempts/" + attemptId).body();

        assertThat(r.status()).isEqualTo(204);
        assertThat(storage.contains(key)).isFalse();
        assertThat(after.get("audioUrl").isNull()).isTrue();
        assertThat(after.get("result").get("total").asDouble()).isEqualTo(detail.get("result").get("total").asDouble());
    }
}
