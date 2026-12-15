package com.prova.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.analysis.AnalysisWorker;
import com.prova.attempt.AttemptRepository;
import com.prova.consent.ConsentProperties;
import com.prova.support.ApiClient;
import com.prova.support.Flows;
import com.prova.support.InMemoryObjectStorage;
import com.prova.support.RecordingMailSender;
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
class SignInIT {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    RecordingMailSender mail;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    InMemoryObjectStorage storage;

    @Autowired
    AnalysisWorker worker;

    @Autowired
    AttemptRepository attempts;

    @Autowired
    ConsentProperties consents;

    ApiClient api;
    Flows flows;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
        flows = new Flows(api, storage, worker, attempts, consents);
        worker.drain();
    }

    static String uniqueEmail() {
        return "kisi-" + UUID.randomUUID() + "@ornek.test";
    }

    long attemptsOf(String userId) {
        return jdbc.sql("select count(*) from attempts where user_id = :id").param("id", UUID.fromString(userId))
                .query(Long.class).single();
    }

    @Nested
    class Apple {

        @Test
        void shouldCreateAccountWhenSigningInWithoutGuest() {
            ApiClient.Response r = api.post(null, "/v1/auth/apple",
                    Map.of("identityToken", "mock:apple-" + UUID.randomUUID()));

            assertThat(r.status()).isEqualTo(200);
            assertThat(r.body().get("guest").asBoolean()).isFalse();
        }

        @Test
        void shouldUpgradeGuestInPlaceAndKeepItsAttempts() {
            JsonNode guest = api.guest();
            String token = guest.get("accessToken").asString();
            flows.consent(token);
            flows.completeAttempt(token, "READING", "readingTextId", "rt-1-01");

            ApiClient.Response r = api.post(token, "/v1/auth/apple",
                    Map.of("identityToken", "mock:apple-" + UUID.randomUUID()));

            assertThat(r.body().get("userId").asString()).isEqualTo(guest.get("userId").asString());
            assertThat(r.body().get("guest").asBoolean()).isFalse();
            assertThat(attemptsOf(guest.get("userId").asString())).isEqualTo(1);
        }

        @Test
        void shouldMoveGuestDataIntoExistingAccount() {
            String sub = "apple-" + UUID.randomUUID();
            String accountId = api.post(null, "/v1/auth/apple", Map.of("identityToken", "mock:" + sub)).body()
                    .get("userId").asString();
            JsonNode guest = api.guest();
            String token = guest.get("accessToken").asString();
            flows.consent(token);
            flows.completeAttempt(token, "READING", "readingTextId", "rt-1-02");

            ApiClient.Response r = api.post(token, "/v1/auth/apple", Map.of("identityToken", "mock:" + sub));

            assertThat(r.body().get("userId").asString()).isEqualTo(accountId);
            assertThat(attemptsOf(accountId)).isEqualTo(1);
            assertThat(api.get(token, "/v1/me").status()).as("guest no longer exists").isEqualTo(401);
            String accountToken = r.body().get("accessToken").asString();
            assertThat(api.get(accountToken, "/v1/me").body().get("consents")).hasSize(1);
        }

        @Test
        void shouldRejectInvalidAppleToken() {
            ApiClient.Response r = api.post(null, "/v1/auth/apple", Map.of("identityToken", "forged"));

            assertThat(r.status()).isEqualTo(401);
            assertThat(r.body().get("code").asString()).isEqualTo("INVALID_APPLE_TOKEN");
        }
    }

    @Nested
    class Email {

        @Test
        void shouldSignInWithCodeAndReturnSameAccountNextTime() {
            String email = uniqueEmail();
            api.post(null, "/v1/auth/email/request-code", Map.of("email", email));
            ApiClient.Response first = api.post(null, "/v1/auth/email/verify",
                    Map.of("email", email, "code", mail.lastCode(email)));
            api.post(null, "/v1/auth/email/request-code", Map.of("email", email.toUpperCase()));
            ApiClient.Response second = api.post(null, "/v1/auth/email/verify",
                    Map.of("email", email, "code", mail.lastCode(email)));

            assertThat(first.status()).isEqualTo(200);
            assertThat(second.body().get("userId").asString()).isEqualTo(first.body().get("userId").asString());
            assertThat(api.get(first.body().get("accessToken").asString(), "/v1/me").body().get("email").asString())
                    .isEqualTo(email);
        }

        @Test
        void shouldRejectWrongCodeAndUsedCode() {
            String email = uniqueEmail();
            api.post(null, "/v1/auth/email/request-code", Map.of("email", email));
            String code = mail.lastCode(email);
            String wrong = code.equals("000000") ? "111111" : "000000";

            ApiClient.Response bad = api.post(null, "/v1/auth/email/verify", Map.of("email", email, "code", wrong));
            ApiClient.Response good = api.post(null, "/v1/auth/email/verify", Map.of("email", email, "code", code));
            ApiClient.Response reused = api.post(null, "/v1/auth/email/verify", Map.of("email", email, "code", code));

            assertThat(bad.status()).isEqualTo(401);
            assertThat(bad.body().get("code").asString()).isEqualTo("INVALID_CODE");
            assertThat(good.status()).isEqualTo(200);
            assertThat(reused.status()).isEqualTo(401);
        }

        @Test
        void shouldLockCodeAfterTooManyWrongTries() {
            String email = uniqueEmail();
            api.post(null, "/v1/auth/email/request-code", Map.of("email", email));
            String code = mail.lastCode(email);
            String wrong = code.equals("000000") ? "111111" : "000000";
            for (int i = 0; i < 5; i++) {
                api.post(null, "/v1/auth/email/verify", Map.of("email", email, "code", wrong));
            }

            assertThat(api.post(null, "/v1/auth/email/verify", Map.of("email", email, "code", code)).status())
                    .isEqualTo(401);
        }

        @Test
        void shouldLimitCodeRequestsPerHour() {
            String email = uniqueEmail();
            for (int i = 0; i < 5; i++) {
                assertThat(api.post(null, "/v1/auth/email/request-code", Map.of("email", email)).status())
                        .isEqualTo(202);
            }

            ApiClient.Response r = api.post(null, "/v1/auth/email/request-code", Map.of("email", email));

            assertThat(r.status()).isEqualTo(429);
            assertThat(r.body().get("code").asString()).isEqualTo("TOO_MANY_CODES");
        }

        @Test
        void shouldRejectMalformedEmail() {
            assertThat(api.post(null, "/v1/auth/email/request-code", Map.of("email", "değil")).status())
                    .isEqualTo(400);
        }
    }
}
