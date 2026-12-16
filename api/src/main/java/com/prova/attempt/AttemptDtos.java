package com.prova.attempt;

import com.prova.scoring.CameraMetrics;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public final class AttemptDtos {

    private AttemptDtos() {
    }

    public record CreateAttemptRequest(
            @NotNull AttemptType type,
            String readingTextId,
            String questionId,
            String lessonId,
            UUID sessionId,
            @NotBlank @Size(max = 80) String idempotencyKey,
            @NotNull @Min(1) @Max(600_000) Integer durationMs,
            Boolean cameraEnabled) {

        /** Optional in JSON; absent means the camera was off. */
        public boolean camera() {
            return Boolean.TRUE.equals(cameraEnabled);
        }
    }

    public record CameraPayload(
            @NotNull @Min(0) @Max(1) Double gazeRatio,
            @NotNull @Min(0) @Max(1) Double headStability,
            @NotNull @Min(0) @Max(1) Double framingRatio,
            @Min(0) @Max(1) Double smileRatio) {

        public CameraMetrics toMetrics() {
            return new CameraMetrics(gazeRatio, headStability, framingRatio, smileRatio);
        }
    }

    public record SubmitRequest(@Valid CameraPayload camera) {
    }

    public record Upload(URI url, String method, Map<String, String> headers, Instant expiresAt) {
    }

    public record AttemptCreated(AttemptSummary attempt, Upload upload) {
    }

    public record AttemptSummary(UUID id, AttemptType type, AttemptStatus status, String readingTextId,
            String questionId, String lessonId, UUID sessionId, Integer durationMs, boolean cameraEnabled,
            String failureReason, Instant createdAt, Instant completedAt, BigDecimal total) {
    }

    /** {@code beta} stays true until the scores are calibrated against instructors (SPEC 12). */
    public record AttemptDetail(AttemptSummary attempt, String stage, Result result, URI audioUrl) {
    }

    public record Result(BigDecimal total, boolean beta, String scoringVersion, JsonNode criteria,
            JsonNode priorityFix, String transcript, JsonNode words, JsonNode metrics, JsonNode evaluation) {
    }

    /** First and latest completed answer to one question; {@code latest} is null until there are two. */
    public record Comparison(String questionId, long completedCount, AttemptDetail first, AttemptDetail latest) {
    }

    public record Page(List<AttemptSummary> items, String nextCursor) {
    }
}
