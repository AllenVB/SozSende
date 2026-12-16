package com.prova.subscription;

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
import java.util.HashMap;
import java.util.List;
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
class SubscriptionIT {

    static final String WEBHOOK_AUTH = "Bearer test-webhook-secret";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    InMemoryObjectStorage storage;

    @Autowired
    AttemptRepository attempts;

    @Autowired
    EntitlementSource source;

    @Autowired
    SubscriptionProperties properties;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    AnalysisWorker worker;

    @Autowired
    ConsentProperties consents;

    ApiClient api;
    Flows flows;
    MockEntitlementSource store;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
        flows = new Flows(api, storage, worker, attempts, consents);
        store = (MockEntitlementSource) source;
    }

    /** A consenting non-guest user; guests meet the guest limit before the free one. */
    String account() {
        String token = api.guestToken();
        flows.consent(token);
        jdbc.sql("update users set is_guest = false where id = :id").param("id", id(token)).update();
        return token;
    }

    UUID id(String token) {
        return UUID.fromString(api.get(token, "/v1/me").body().get("id").asString());
    }

    void usedToday(UUID user, int count) {
        for (int i = 0; i < count; i++) {
            UUID id = UUID.randomUUID();
            jdbc.sql("""
                    insert into attempts (id, user_id, type, reading_text_id, status, idempotency_key, created_at,
                      submitted_at, completed_at)
                    values (:id, :user, 'READING', 'rt-1-04', 'COMPLETED', :key, now(), now(), now())
                    """).param("id", id).param("user", user).param("key", id.toString()).update();
        }
    }

    ApiClient.Response submitOne(String token) {
        Map<String, Object> body = new HashMap<>();
        body.put("type", "READING");
        body.put("readingTextId", "rt-1-04");
        body.put("idempotencyKey", UUID.randomUUID().toString());
        body.put("durationMs", 20_000);
        ApiClient.Response created = api.post(token, "/v1/attempts", body);
        assertThat(created.status()).as("create %s", created.body()).isEqualTo(201);
        String attemptId = created.body().get("attempt").get("id").asString();
        storage.put(attempts.findById(UUID.fromString(attemptId)).orElseThrow().getAudioKey(),
                TestAudio.builder().speechLike(20_000).wav());
        return api.post(token, "/v1/attempts/" + attemptId + "/submit", null);
    }

    @Nested
    class Plans {

        @Test
        void shouldStartOnTheFreePlan() {
            JsonNode view = api.get(account(), "/v1/subscription").body();

            assertThat(view.get("premium").asBoolean()).isFalse();
            assertThat(view.get("freeDailyAnalyses").asInt()).isEqualTo(properties.freeDailyAnalyses());
        }

        @Test
        void shouldStopFreeUserAtTheFreeDailyLimit() {
            String token = account();
            usedToday(id(token), properties.freeDailyAnalyses());

            ApiClient.Response r = submitOne(token);

            assertThat(r.status()).isEqualTo(403);
            assertThat(r.body().get("code").asString()).isEqualTo("FREE_LIMIT");
        }

        @Test
        void shouldLetSubscriberPastTheFreeLimitAfterSync() {
            String token = account();
            UUID user = id(token);
            usedToday(user, properties.freeDailyAnalyses());
            Instant end = Instant.now().plus(Duration.ofDays(30));
            store.grant(user, "prova_monthly", end);

            JsonNode view = api.post(token, "/v1/subscription/sync", null).body();
            ApiClient.Response r = submitOne(token);

            assertThat(view.get("premium").asBoolean()).isTrue();
            assertThat(view.get("productId").asString()).isEqualTo("prova_monthly");
            assertThat(r.status()).isEqualTo(202);
        }

        @Test
        void shouldFallBackToFreeWhenStoreReportsExpiry() {
            String token = account();
            UUID user = id(token);
            store.grant(user, "prova_monthly", Instant.now().plus(Duration.ofDays(30)));
            api.post(token, "/v1/subscription/sync", null);

            store.expire(user, Instant.now().minus(Duration.ofMinutes(1)));
            JsonNode view = api.post(token, "/v1/subscription/sync", null).body();

            assertThat(view.get("premium").asBoolean()).isFalse();
        }

        @Test
        void shouldTreatStoredSubscriptionPastItsEndAsFree() {
            String token = account();
            UUID user = id(token);
            jdbc.sql("""
                    insert into subscriptions (user_id, plan, status, expires_at)
                    values (:user, 'prova_monthly', 'ACTIVE', :end)
                    """).param("user", user).param("end", Timestamp.from(Instant.now().minusSeconds(60))).update();

            assertThat(api.get(token, "/v1/subscription").body().get("premium").asBoolean()).isFalse();
        }
    }

    @Nested
    class Webhook {

        ApiClient.Response webhook(String auth, Object body) {
            return api.postWithHeaders("/v1/webhooks/revenuecat", auth == null ? Map.of() : Map.of("Authorization", auth),
                    body);
        }

        @Test
        void shouldRejectMissingOrWrongCredentials() {
            Map<String, Object> body = Map.of("event", Map.of("type", "INITIAL_PURCHASE", "app_user_id", "x"));

            assertThat(webhook(null, body).status()).isEqualTo(401);
            assertThat(webhook("Bearer wrong", body).status()).isEqualTo(401);
        }

        @Test
        void shouldResyncEveryKnownUserNamedInTheEventFromTheStore() {
            String token = account();
            UUID user = id(token);
            store.grant(user, "prova_yearly", Instant.now().plus(Duration.ofDays(365)));
            Map<String, Object> event = new HashMap<>();
            event.put("type", "TRANSFER");
            event.put("transferred_from", List.of("$RCAnonymousID:abc"));
            event.put("transferred_to", List.of(user.toString(), UUID.randomUUID().toString()));

            ApiClient.Response r = webhook(WEBHOOK_AUTH, Map.of("event", event));

            assertThat(r.status()).isEqualTo(200);
            assertThat(r.body().get("synced").asInt()).isEqualTo(1);
            assertThat(api.get(token, "/v1/subscription").body().get("premium").asBoolean()).isTrue();
        }

        @Test
        void shouldNotGrantAnythingTheStoreDoesNotConfirm() {
            String token = account();
            UUID user = id(token);
            Map<String, Object> event = Map.of("type", "INITIAL_PURCHASE", "app_user_id", user.toString(),
                    "entitlement_ids", List.of("premium"), "expiration_at_ms", 4_102_444_800_000L);

            webhook(WEBHOOK_AUTH, Map.of("event", event));

            assertThat(api.get(token, "/v1/subscription").body().get("premium").asBoolean()).isFalse();
        }
    }
}
