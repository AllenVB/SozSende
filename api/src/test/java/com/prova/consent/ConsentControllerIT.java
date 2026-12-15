package com.prova.consent;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.support.ApiClient;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class ConsentControllerIT {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    ConsentProperties properties;

    ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
    }

    @Test
    void shouldPublishCurrentVersionWithoutAuthentication() {
        ApiClient.Response r = api.get(null, "/v1/legal/consents");

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body().get(0).get("type").asString()).isEqualTo("AUDIO_PROCESSING");
        assertThat(r.body().get(0).get("currentVersion").asString())
                .isEqualTo(properties.currentVersion(ConsentType.AUDIO_PROCESSING));
    }

    @Test
    void shouldRecordConsentWithVersionAndShowItOnProfile() {
        String token = api.guestToken();
        String version = properties.currentVersion(ConsentType.AUDIO_PROCESSING);

        ApiClient.Response granted = api.post(token, "/v1/consents",
                Map.of("type", "AUDIO_PROCESSING", "textVersion", version));
        ApiClient.Response me = api.get(token, "/v1/me");

        assertThat(granted.status()).isEqualTo(201);
        assertThat(granted.body().get("textVersion").asString()).isEqualTo(version);
        assertThat(me.body().get("consents").get(0).get("textVersion").asString()).isEqualTo(version);
    }

    @Test
    void shouldRejectOutdatedConsentVersion() {
        String token = api.guestToken();

        ApiClient.Response r = api.post(token, "/v1/consents",
                Map.of("type", "AUDIO_PROCESSING", "textVersion", "1999-01-v0"));

        assertThat(r.status()).isEqualTo(409);
        assertThat(r.body().get("code").asString()).isEqualTo("CONSENT_VERSION_OUTDATED");
    }

    @Test
    void shouldKeepHistoryWhenConsentIsRevoked() {
        String token = api.guestToken();
        String version = properties.currentVersion(ConsentType.AUDIO_PROCESSING);
        api.post(token, "/v1/consents", Map.of("type", "AUDIO_PROCESSING", "textVersion", version));

        ApiClient.Response revoked = api.delete(token, "/v1/consents/AUDIO_PROCESSING");
        ApiClient.Response me = api.get(token, "/v1/me");

        assertThat(revoked.status()).isEqualTo(204);
        assertThat(me.body().get("consents").get(0).get("revokedAt").isNull()).isFalse();
    }
}
