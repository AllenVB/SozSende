package com.prova.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.support.ApiClient;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class AuthControllerIT {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
    }

    @Test
    void shouldCreateGuestWhoCanCallProtectedEndpoints() {
        JsonNode tokens = api.guest();

        ApiClient.Response me = api.get(tokens.get("accessToken").asString(), "/v1/me");

        assertThat(tokens.get("guest").asBoolean()).isTrue();
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.body().get("id").asString()).isEqualTo(tokens.get("userId").asString());
        assertThat(me.body().get("guest").asBoolean()).isTrue();
    }

    @Test
    void shouldRotateRefreshTokenWhenRefreshing() {
        JsonNode tokens = api.guest();
        String first = tokens.get("refreshToken").asString();

        ApiClient.Response refreshed = api.post(null, "/v1/auth/refresh", Map.of("refreshToken", first));

        assertThat(refreshed.status()).isEqualTo(200);
        assertThat(refreshed.body().get("refreshToken").asString()).isNotEqualTo(first);
        assertThat(refreshed.body().get("userId").asString()).isEqualTo(tokens.get("userId").asString());
    }

    @Test
    void shouldRevokeWholeFamilyWhenRotatedTokenIsReused() {
        String first = api.guest().get("refreshToken").asString();
        String second = api.post(null, "/v1/auth/refresh", Map.of("refreshToken", first)).body()
                .get("refreshToken").asString();

        ApiClient.Response reuse = api.post(null, "/v1/auth/refresh", Map.of("refreshToken", first));
        ApiClient.Response afterReuse = api.post(null, "/v1/auth/refresh", Map.of("refreshToken", second));

        assertThat(reuse.status()).isEqualTo(401);
        assertThat(reuse.body().get("code").asString()).isEqualTo("INVALID_REFRESH_TOKEN");
        assertThat(afterReuse.status()).isEqualTo(401);
    }

    @Test
    void shouldRejectUnknownRefreshToken() {
        ApiClient.Response r = api.post(null, "/v1/auth/refresh", Map.of("refreshToken", "nope"));

        assertThat(r.status()).isEqualTo(401);
    }
}
