package com.prova.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.auth.AppleAccountRevoker;
import com.prova.auth.MockAppleAccountRevoker;
import com.prova.support.ApiClient;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** App Store 5.1.1(v): deleting an Apple-linked account revokes Apple's authorization first. */
@IntegrationTest
class AppleAccountDeletionIT {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    AppleAccountRevoker revoker;

    ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
    }

    record AppleAccount(String token, UUID userId, String subject) {
    }

    AppleAccount appleAccount() {
        String subject = "apple-" + UUID.randomUUID();
        JsonNode pair = api.post(null, "/v1/auth/apple", Map.of("identityToken", "mock:" + subject)).body();
        return new AppleAccount(pair.get("accessToken").asString(), UUID.fromString(pair.get("userId").asString()),
                subject);
    }

    long users(UUID id) {
        return jdbc.sql("select count(*) from users where id = :id").param("id", id).query(Long.class).single();
    }

    @Test
    void shouldRevokeAppleAuthorizationThenDeleteTheAccount() {
        AppleAccount account = appleAccount();

        ApiClient.Response r = api.delete(account.token(), "/v1/me",
                Map.of("appleAuthorizationCode", "mock:" + account.subject()));

        assertThat(r.status()).isEqualTo(204);
        assertThat(((MockAppleAccountRevoker) revoker).revokedSubjects()).contains(account.subject());
        assertThat(users(account.userId())).isZero();
    }

    @Test
    void shouldAskForAppleConfirmationAndKeepTheAccountWhenNoCodeIsSent() {
        AppleAccount account = appleAccount();

        ApiClient.Response r = api.delete(account.token(), "/v1/me");

        assertThat(r.status()).isEqualTo(400);
        assertThat(r.body().get("code").asString()).isEqualTo("APPLE_REAUTH_REQUIRED");
        assertThat(users(account.userId())).isOne();
    }

    @Test
    void shouldKeepTheAccountWhenTheCodeBelongsToAnotherAppleId() {
        AppleAccount account = appleAccount();

        ApiClient.Response r = api.delete(account.token(), "/v1/me",
                Map.of("appleAuthorizationCode", "mock:apple-someone-else"));

        assertThat(r.status()).isEqualTo(403);
        assertThat(r.body().get("code").asString()).isEqualTo("APPLE_ACCOUNT_MISMATCH");
        assertThat(users(account.userId())).isOne();
    }

    @Test
    void shouldKeepTheAccountWhenTheCodeIsInvalid() {
        AppleAccount account = appleAccount();

        ApiClient.Response r = api.delete(account.token(), "/v1/me", Map.of("appleAuthorizationCode", "garbage"));

        assertThat(r.status()).isEqualTo(400);
        assertThat(r.body().get("code").asString()).isEqualTo("APPLE_CODE_INVALID");
        assertThat(users(account.userId())).isOne();
    }

    @Test
    void shouldDeleteAGuestWithoutAnyAppleStep() {
        JsonNode guest = api.guest();
        UUID id = UUID.fromString(guest.get("userId").asString());

        ApiClient.Response r = api.delete(guest.get("accessToken").asString(), "/v1/me",
                Map.of("appleAuthorizationCode", "mock:ignored"));

        assertThat(r.status()).isEqualTo(204);
        assertThat(users(id)).isZero();
        assertThat(((MockAppleAccountRevoker) revoker).revokedSubjects()).doesNotContain("ignored");
    }
}
