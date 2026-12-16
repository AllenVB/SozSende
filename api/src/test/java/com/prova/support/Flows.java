package com.prova.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.analysis.AnalysisWorker;
import com.prova.attempt.AttemptRepository;
import com.prova.consent.ConsentProperties;
import com.prova.consent.ConsentType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** Multi-step helpers shared by integration tests. */
public record Flows(ApiClient api, InMemoryObjectStorage storage, AnalysisWorker worker,
        AttemptRepository attempts, ConsentProperties consents) {

    public void consent(String token) {
        assertThat(api.post(token, "/v1/consents", Map.of("type", "AUDIO_PROCESSING",
                "textVersion", consents.currentVersion(ConsentType.AUDIO_PROCESSING))).status()).isEqualTo(201);
    }

    /** Creates, uploads, submits and analyses one attempt; returns its detail. */
    public JsonNode completeAttempt(String token, String type, String targetField, String targetId) {
        return completeAttempt(token, type, targetField, targetId,
                TestAudio.builder().silence(300).speechLike(20_000).silence(300).wav());
    }

    public JsonNode completeAttempt(String token, String type, String targetField, String targetId, byte[] wav) {
        return completeAttempt(token, type, targetField, targetId, wav, false, null);
    }

    /** {@code camera} is the submit body's on-device measurements, or null. */
    public JsonNode completeAttempt(String token, String type, String targetField, String targetId, byte[] wav,
            boolean cameraEnabled, Map<String, Object> camera) {
        Map<String, Object> body = new HashMap<>();
        body.put("type", type);
        body.put(targetField, targetId);
        body.put("idempotencyKey", UUID.randomUUID().toString());
        body.put("durationMs", 20_000);
        body.put("cameraEnabled", cameraEnabled);
        ApiClient.Response created = api.post(token, "/v1/attempts", body);
        assertThat(created.status()).as("create %s", created.body()).isEqualTo(201);
        String id = created.body().get("attempt").get("id").asString();
        storage.put(attempts.findById(UUID.fromString(id)).orElseThrow().getAudioKey(), wav);
        ApiClient.Response submitted = api.post(token, "/v1/attempts/" + id + "/submit",
                camera == null ? null : Map.of("camera", camera));
        assertThat(submitted.status()).as("submit %s", submitted.body()).isEqualTo(202);
        worker.drain();
        return api.get(token, "/v1/attempts/" + id).body();
    }
}
