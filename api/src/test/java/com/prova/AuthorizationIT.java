package com.prova;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.support.ApiClient;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.json.JsonMapper;

/** Every protected endpoint refuses anonymous callers and garbage tokens (SPEC 10). */
@IntegrationTest
class AuthorizationIT {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
    }

    ApiClient.Response call(String method, String path, String token) {
        return switch (method) {
            case "GET" -> api.get(token, path);
            case "POST" -> api.post(token, path, Map.of());
            case "PATCH" -> api.patch(token, path, Map.of());
            case "DELETE" -> api.delete(token, path);
            default -> throw new IllegalArgumentException(method);
        };
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        "GET, /v1/me",
        "PATCH, /v1/me/profile",
        "DELETE, /v1/me",
        "GET, /v1/me/export",
        "DELETE, /v1/me/recordings",
        "GET, /v1/units",
        "GET, /v1/progress",
        "GET, /v1/sessions/00000000-0000-0000-0000-000000000001",
        "GET, /v1/me/question-history",
        "GET, /v1/me/job-questions",
        "POST, /v1/me/job-questions",
        "GET, /v1/me/cv-questions",
        "POST, /v1/me/cv-questions",
        "GET, /v1/subscription",
        "POST, /v1/subscription/sync",
        "POST, /v1/consents",
        "DELETE, /v1/consents/AUDIO_PROCESSING",
        "GET, /v1/questions",
        "GET, /v1/reading-texts",
        "POST, /v1/attempts",
        "GET, /v1/attempts",
        "GET, /v1/attempts/comparison?questionId=q-hr-01",
        "GET, /v1/attempts/00000000-0000-0000-0000-000000000001",
        "POST, /v1/attempts/00000000-0000-0000-0000-000000000001/submit",
        "DELETE, /v1/attempts/00000000-0000-0000-0000-000000000001",
    })
    void shouldRejectAnonymousAndForgedTokens(String method, String path) {
        assertThat(call(method, path, null).status()).isEqualTo(401);
        assertThat(call(method, path, "not-a-jwt").status()).isEqualTo(401);
        assertThat(call(method, path, UUID.randomUUID().toString()).status()).isEqualTo(401);
    }
}
