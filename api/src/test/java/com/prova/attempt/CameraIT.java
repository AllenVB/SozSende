package com.prova.attempt;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.analysis.AnalysisWorker;
import com.prova.consent.ConsentProperties;
import com.prova.support.ApiClient;
import com.prova.support.Flows;
import com.prova.support.InMemoryObjectStorage;
import com.prova.support.TestAudio;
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

/** SPEC phase 4: only numbers reach the server, and a camera that was off leaves the total pro-rated. */
@IntegrationTest
class CameraIT {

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

    static byte[] answer() {
        return TestAudio.builder().silence(300).speechLike(20_000).silence(300).wav();
    }

    static Map<String, Object> camera(double gaze, double stability, double framing, Double smile) {
        Map<String, Object> c = new HashMap<>();
        c.put("gazeRatio", gaze);
        c.put("headStability", stability);
        c.put("framingRatio", framing);
        c.put("smileRatio", smile);
        return c;
    }

    static JsonNode criterion(JsonNode result, String name) {
        for (JsonNode c : result.get("criteria")) {
            if (c.get("criterion").asString().equals(name)) {
                return c;
            }
        }
        throw new AssertionError("no " + name);
    }

    @Test
    void shouldScoreCameraFromOnDeviceRatiosWhenCameraWasOn() {
        String token = api.guestToken();
        flows.consent(token);

        JsonNode detail = flows.completeAttempt(token, "INTERVIEW", "questionId", "q-hr-01", answer(), true,
                camera(0.8, 0.9, 1.0, 0.2));

        UUID id = UUID.fromString(detail.get("attempt").get("id").asString());
        // 0.5 x 80 + 0.25 x 90 + 0.25 x 100
        assertThat(criterion(detail.get("result"), "CAMERA").get("score").asDouble()).isEqualTo(87.5);
        assertThat(detail.get("attempt").get("cameraEnabled").asBoolean()).isTrue();
        String stored = jdbc.sql("select camera::text from attempt_metrics where attempt_id = :id")
                .param("id", id).query(String.class).single();
        assertThat(json.readTree(stored).propertyNames())
                .containsExactlyInAnyOrder("gazeRatio", "headStability", "framingRatio", "smileRatio");
    }

    @Test
    void shouldLeaveCameraOutOfTotalWhenCameraWasOff() {
        String token = api.guestToken();
        flows.consent(token);

        JsonNode detail = flows.completeAttempt(token, "INTERVIEW", "questionId", "q-hr-01", answer(), false,
                camera(0.0, 0.0, 0.0, null));

        JsonNode result = detail.get("result");
        assertThat(criterion(result, "CAMERA").get("score").isNull()).isTrue();
        double weighted = 0;
        double weights = 0;
        for (JsonNode c : result.get("criteria")) {
            if (!c.get("score").isNull()) {
                weighted += c.get("score").asDouble() * c.get("weight").asDouble();
                weights += c.get("weight").asDouble();
            }
        }
        assertThat(weights).isEqualTo(85.0);
        assertThat(result.get("total").asDouble()).isCloseTo(weighted / weights, org.assertj.core.data.Offset.offset(0.051));
    }

    @Test
    void shouldRejectRatiosOutsideZeroToOne() {
        String token = api.guestToken();
        flows.consent(token);
        Map<String, Object> body = new HashMap<>();
        body.put("type", "INTERVIEW");
        body.put("questionId", "q-hr-01");
        body.put("idempotencyKey", UUID.randomUUID().toString());
        body.put("durationMs", 20_000);
        body.put("cameraEnabled", true);
        String id = api.post(token, "/v1/attempts", body).body().get("attempt").get("id").asString();
        storage.put(attempts.findById(UUID.fromString(id)).orElseThrow().getAudioKey(), answer());

        ApiClient.Response r = api.post(token, "/v1/attempts/" + id + "/submit",
                Map.of("camera", camera(1.4, 0.5, 0.5, null)));

        assertThat(r.status()).isEqualTo(400);
    }
}
