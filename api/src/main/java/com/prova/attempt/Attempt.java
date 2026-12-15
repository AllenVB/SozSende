package com.prova.attempt;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "attempts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Attempt {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttemptType type;

    @Column(name = "question_id")
    private String questionId;

    @Column(name = "reading_text_id")
    private String readingTextId;

    @Column(name = "lesson_id")
    private String lessonId;

    @Column(name = "session_id")
    private UUID sessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttemptStatus status;

    @Column(name = "audio_key")
    private String audioKey;

    @Column(name = "duration_ms")
    private Integer durationMs;

    @Column(name = "camera_enabled", nullable = false)
    private boolean cameraEnabled;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    static Attempt create(UUID userId, AttemptType type, String readingTextId, String questionId, String lessonId,
            UUID sessionId, int durationMs, boolean cameraEnabled, String idempotencyKey, Instant now) {
        Attempt a = new Attempt();
        a.id = UUID.randomUUID();
        a.userId = userId;
        a.type = type;
        a.readingTextId = readingTextId;
        a.questionId = questionId;
        a.lessonId = lessonId;
        a.sessionId = sessionId;
        a.durationMs = durationMs;
        a.cameraEnabled = cameraEnabled;
        a.idempotencyKey = idempotencyKey;
        a.status = AttemptStatus.CREATED;
        a.audioKey = "u/" + userId + "/a/" + a.id + ".m4a";
        a.createdAt = now;
        return a;
    }

    void markUploaded(Instant now) {
        status = AttemptStatus.UPLOADED;
        submittedAt = now;
    }

    public void markProcessing() {
        status = AttemptStatus.PROCESSING;
    }

    public void complete(Instant now) {
        status = AttemptStatus.COMPLETED;
        completedAt = now;
        failureReason = null;
    }

    public void insufficient(String reason, Instant now) {
        status = AttemptStatus.INSUFFICIENT_AUDIO;
        failureReason = reason;
        completedAt = now;
    }

    public void fail(String reason, Instant now) {
        status = AttemptStatus.FAILED;
        failureReason = reason;
        completedAt = now;
    }

    public void forgetAudio() {
        audioKey = null;
    }
}
