package com.prova.attempt;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.analysis.AnalysisWorker;
import com.prova.consent.ConsentProperties;
import com.prova.consent.ConsentType;
import com.prova.support.ApiClient;
import com.prova.support.InMemoryObjectStorage;
import com.prova.support.TestAudio;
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
class AttemptFlowIT {

    static final String TEXT_ID = "rt-1-01";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    InMemoryObjectStorage storage;

    @Autowired
    AnalysisWorker worker;

    @Autowired
    ConsentProperties consentProperties;

    @Autowired
    AttemptRepository attempts;

    @Autowired
    JdbcClient jdbc;

    ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
        // Jobs left by other test classes sharing the database must not leak into these assertions.
        worker.drain();
    }

    String consentingGuest() {
        String token = api.guestToken();
        api.post(token, "/v1/consents", Map.of("type", "AUDIO_PROCESSING",
                "textVersion", consentProperties.currentVersion(ConsentType.AUDIO_PROCESSING)));
        return token;
    }

    JsonNode create(String token, String key, int durationMs) {
        Map<String, Object> body = new HashMap<>();
        body.put("type", "READING");
        body.put("readingTextId", TEXT_ID);
        body.put("idempotencyKey", key);
        body.put("durationMs", durationMs);
        ApiClient.Response r = api.post(token, "/v1/attempts", body);
        assertThat(r.status()).as("create %s", r.body()).isEqualTo(201);
        return r.body();
    }

    String upload(JsonNode created, byte[] wav) {
        UUID id = UUID.fromString(created.get("attempt").get("id").asString());
        String key = attempts.findById(id).orElseThrow().getAudioKey();
        storage.put(key, wav);
        return id.toString();
    }

    @Nested
    class HappyPath {

        @Test
        void shouldScoreReadingAttemptEndToEndWithMockProviders() {
            String token = consentingGuest();
            JsonNode created = create(token, "k-happy", 20_000);
            String id = upload(created, TestAudio.builder().silence(300).speechLike(20_000).silence(300).wav());

            ApiClient.Response submitted = api.post(token, "/v1/attempts/" + id + "/submit", null);
            int handled = worker.drain();
            ApiClient.Response detail = api.get(token, "/v1/attempts/" + id);

            assertThat(created.get("upload").get("method").asString()).isEqualTo("PUT");
            assertThat(submitted.status()).isEqualTo(202);
            assertThat(submitted.body().get("status").asString()).isEqualTo("UPLOADED");
            assertThat(handled).isEqualTo(1);
            assertThat(detail.status()).isEqualTo(200);
            JsonNode attempt = detail.body().get("attempt");
            JsonNode result = detail.body().get("result");
            assertThat(attempt.get("status").asString()).isEqualTo("COMPLETED");
            assertThat(result.get("total").asDouble()).isBetween(0.0, 100.0);
            assertThat(result.get("beta").asBoolean()).isTrue();
            assertThat(result.get("scoringVersion").asString()).isEqualTo("2026.12-v1");
            assertThat(result.get("transcript").asString()).startsWith("Her sabah");
            assertThat(result.get("priorityFix").get("code").asString()).isNotBlank();
            assertThat(detail.body().get("audioUrl").asString()).contains("op=get");
        }

        @Test
        void shouldReturnSameAttemptWhenCreateIsRepeatedWithSameKey() {
            String token = consentingGuest();

            JsonNode first = create(token, "k-same", 20_000);
            JsonNode second = create(token, "k-same", 20_000);

            assertThat(second.get("attempt").get("id").asString())
                    .isEqualTo(first.get("attempt").get("id").asString());
        }

        @Test
        void shouldQueueAnalysisOnlyOnceWhenSubmittedTwice() {
            String token = consentingGuest();
            String id = upload(create(token, "k-twice", 20_000), TestAudio.builder().speechLike(20_000).wav());

            api.post(token, "/v1/attempts/" + id + "/submit", null);
            ApiClient.Response again = api.post(token, "/v1/attempts/" + id + "/submit", null);
            long jobs = jdbc.sql("select count(*) from analysis_jobs where attempt_id = :id")
                    .param("id", UUID.fromString(id)).query(Long.class).single();

            assertThat(again.status()).isEqualTo(202);
            assertThat(jobs).isEqualTo(1);
            assertThat(worker.drain()).isEqualTo(1);
            assertThat(worker.drain()).isZero();
        }

        @Test
        void shouldListNewestFirstWithCursor() {
            String token = consentingGuest();
            create(token, "k-list-1", 20_000);
            create(token, "k-list-2", 20_000);
            create(token, "k-list-3", 20_000);

            ApiClient.Response page1 = api.get(token, "/v1/attempts?limit=2");
            String cursor = page1.body().get("nextCursor").asString();
            ApiClient.Response page2 = api.get(token, "/v1/attempts?limit=2&cursor=" + cursor);

            assertThat(page1.body().get("items")).hasSize(2);
            assertThat(page2.body().get("items")).hasSize(1);
            assertThat(page2.body().get("nextCursor").isNull()).isTrue();
        }

        @Test
        void shouldDeleteAttemptAndItsRecording() {
            String token = consentingGuest();
            String id = upload(create(token, "k-del", 20_000), TestAudio.builder().speechLike(20_000).wav());
            String key = attempts.findById(UUID.fromString(id)).orElseThrow().getAudioKey();

            ApiClient.Response deleted = api.delete(token, "/v1/attempts/" + id);

            assertThat(deleted.status()).isEqualTo(204);
            assertThat(storage.contains(key)).isFalse();
            assertThat(api.get(token, "/v1/attempts/" + id).status()).isEqualTo(404);
        }
    }

    @Nested
    class Rejections {

        @Test
        void shouldMarkSilentRecordingAsInsufficientWithoutScore() {
            String token = consentingGuest();
            String id = upload(create(token, "k-silent", 10_000), TestAudio.builder().silence(10_000).wav());

            api.post(token, "/v1/attempts/" + id + "/submit", null);
            worker.drain();
            ApiClient.Response detail = api.get(token, "/v1/attempts/" + id);

            assertThat(detail.body().get("attempt").get("status").asString()).isEqualTo("INSUFFICIENT_AUDIO");
            assertThat(detail.body().get("attempt").get("failureReason").asString()).isNotBlank();
            assertThat(detail.body().get("attempt").get("total").isNull()).isTrue();
        }

        @Test
        void shouldFailAtOnceWithoutRetryWhenUploadIsNotAudio() {
            String token = consentingGuest();
            String id = upload(create(token, "k-garbage", 20_000), "not audio".getBytes());

            api.post(token, "/v1/attempts/" + id + "/submit", null);
            worker.drain();
            ApiClient.Response detail = api.get(token, "/v1/attempts/" + id);

            assertThat(detail.body().get("attempt").get("status").asString()).isEqualTo("FAILED");
            assertThat(detail.body().get("attempt").get("failureReason").asString()).isEqualTo("AUDIO_UNREADABLE");
        }

        @Test
        void shouldHideOtherUsersAttempt() {
            String owner = consentingGuest();
            String id = create(owner, "k-owner", 20_000).get("attempt").get("id").asString();
            String stranger = consentingGuest();

            assertThat(api.get(stranger, "/v1/attempts/" + id).status()).isEqualTo(404);
            assertThat(api.post(stranger, "/v1/attempts/" + id + "/submit", null).status()).isEqualTo(404);
            assertThat(api.delete(stranger, "/v1/attempts/" + id).status()).isEqualTo(404);
        }

        @Test
        void shouldRequireAudioConsentBeforeSubmit() {
            String token = api.guestToken();
            String id = upload(create(token, "k-noconsent", 20_000), TestAudio.builder().speechLike(20_000).wav());

            ApiClient.Response r = api.post(token, "/v1/attempts/" + id + "/submit", null);

            assertThat(r.status()).isEqualTo(403);
            assertThat(r.body().get("code").asString()).isEqualTo("CONSENT_REQUIRED");
        }

        @Test
        void shouldRejectSubmitWhenAudioWasNotUploaded() {
            String token = consentingGuest();
            String id = create(token, "k-noaudio", 20_000).get("attempt").get("id").asString();

            ApiClient.Response r = api.post(token, "/v1/attempts/" + id + "/submit", null);

            assertThat(r.status()).isEqualTo(409);
            assertThat(r.body().get("code").asString()).isEqualTo("AUDIO_NOT_UPLOADED");
        }

        @Test
        void shouldRejectOversizedUploadAndRemoveItFromStorage() {
            String token = consentingGuest();
            JsonNode created = create(token, "k-huge", 20_000);
            String id = upload(created, new byte[26 * 1024 * 1024]);
            String key = attempts.findById(UUID.fromString(id)).orElseThrow().getAudioKey();

            ApiClient.Response r = api.post(token, "/v1/attempts/" + id + "/submit", null);

            assertThat(r.status()).isEqualTo(413);
            assertThat(r.body().get("code").asString()).isEqualTo("AUDIO_TOO_LARGE");
            assertThat(storage.contains(key)).isFalse();
            assertThat(attempts.findById(UUID.fromString(id)).orElseThrow().getStatus())
                    .isEqualTo(AttemptStatus.CREATED);
        }

        @Test
        void shouldRejectTooShortRecording() {
            String token = consentingGuest();
            Map<String, Object> body = Map.of("type", "READING", "readingTextId", TEXT_ID,
                    "idempotencyKey", "k-short", "durationMs", 3_000);

            ApiClient.Response r = api.post(token, "/v1/attempts", body);

            assertThat(r.status()).isEqualTo(400);
            assertThat(r.body().get("code").asString()).isEqualTo("INVALID_DURATION");
        }

        @Test
        void shouldRejectUnknownReadingText() {
            String token = consentingGuest();
            Map<String, Object> body = Map.of("type", "READING", "readingTextId", "rt-9-99",
                    "idempotencyKey", "k-unknown", "durationMs", 20_000);

            assertThat(api.post(token, "/v1/attempts", body).status()).isEqualTo(400);
        }

        @Test
        void shouldAskGuestToCreateAccountAfterFreeAttempts() {
            String token = consentingGuest();
            for (int i = 0; i < 2; i++) {
                String id = upload(create(token, "k-quota-" + i, 20_000), TestAudio.builder().speechLike(20_000)
                        .wav());
                assertThat(api.post(token, "/v1/attempts/" + id + "/submit", null).status()).isEqualTo(202);
                worker.drain();
            }
            String third = upload(create(token, "k-quota-2", 20_000), TestAudio.builder().speechLike(20_000).wav());

            ApiClient.Response r = api.post(token, "/v1/attempts/" + third + "/submit", null);

            assertThat(r.status()).isEqualTo(403);
            assertThat(r.body().get("code").asString()).isEqualTo("ACCOUNT_REQUIRED");
        }
    }
}
