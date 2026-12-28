package com.prova.attempt;

import com.prova.analysis.JobQueue;
import com.prova.analysis.ResultStore;
import com.prova.attempt.AttemptDtos.AttemptCreated;
import com.prova.attempt.AttemptDtos.AttemptDetail;
import com.prova.attempt.AttemptDtos.AttemptSummary;
import com.prova.attempt.AttemptDtos.CreateAttemptRequest;
import com.prova.attempt.AttemptDtos.Page;
import com.prova.attempt.AttemptDtos.Upload;
import com.prova.common.ApiException;
import com.prova.consent.ConsentService;
import com.prova.consent.ConsentType;
import com.prova.content.QuestionRepository;
import com.prova.content.ReadingTextRepository;
import com.prova.subscription.SubscriptionProperties;
import com.prova.subscription.SubscriptionService;
import com.prova.followup.FollowUpStore;
import com.prova.storage.ObjectStorage;
import com.prova.storage.StorageProperties;
import com.prova.user.User;
import com.prova.user.UserRepository;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class AttemptService {

    static final String UPLOAD_CONTENT_TYPE = "audio/mp4";
    /** Attempts that consume quota. INSUFFICIENT_AUDIO and FAILED never count (SPEC 4.3). */
    static final Set<AttemptStatus> COUNTED = EnumSet.of(AttemptStatus.UPLOADED, AttemptStatus.PROCESSING,
            AttemptStatus.COMPLETED);

    private final AttemptRepository attempts;
    private final ReadingTextRepository readingTexts;
    private final QuestionRepository questions;
    private final LessonCatalog lessons;
    private final UserRepository users;
    private final ConsentService consents;
    private final ObjectStorage storage;
    private final StorageProperties storageProperties;
    private final AttemptProperties properties;
    private final JobQueue queue;
    private final ResultStore results;
    private final JsonMapper json;
    private final Clock clock;
    private final SubscriptionService subscriptions;
    private final SubscriptionProperties subscriptionProperties;
    private final FollowUpStore followUps;
    private final DeletedUsageStore deletedUsage;

    /** Creates an attempt and a presigned upload URL. Same idempotency key → same attempt. */
    @Transactional
    public AttemptCreated create(UUID userId, CreateAttemptRequest request) {
        Optional<Attempt> existing = attempts.findByUserIdAndIdempotencyKey(userId, request.idempotencyKey());
        if (existing.isPresent()) {
            return created(existing.get());
        }
        validateTarget(userId, request);
        validateDuration(request);
        Attempt attempt = Attempt.create(userId, request.type(), request.readingTextId(), request.questionId(),
                request.lessonId(), request.sessionId(), request.durationMs(), request.camera(),
                request.idempotencyKey(), clock.instant());
        try {
            attempts.saveAndFlush(attempt);
        } catch (DataIntegrityViolationException e) {
            // Concurrent create with the same key: return the winner.
            return created(attempts.findByUserIdAndIdempotencyKey(userId, request.idempotencyKey()).orElseThrow());
        }
        return created(attempt);
    }

    /**
     * Queues the analysis. Idempotent: an attempt is analysed at most once however often it is submitted
     * (SPEC 3.6). Consent and quotas are checked before the first submit only.
     */
    @Transactional
    public AttemptSummary submit(UUID userId, UUID attemptId, AttemptDtos.CameraPayload camera) {
        Attempt attempt = owned(userId, attemptId);
        if (attempt.getStatus() != AttemptStatus.CREATED) {
            return summary(attempt, null);
        }
        consents.requireActive(userId, ConsentType.AUDIO_PROCESSING);
        quotaProblem(userId, isFreeFollowUp(attempt)).ifPresent(problem -> {
            throw problem;
        });
        long uploaded = storage.size(attempt.getAudioKey());
        if (uploaded < 0) {
            throw ApiException.conflict("AUDIO_NOT_UPLOADED", "Recording has not been uploaded yet");
        }
        if (uploaded > properties.maxUploadBytes()) {
            storage.delete(attempt.getAudioKey());
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "AUDIO_TOO_LARGE",
                    "Recording is larger than the allowed " + properties.maxUploadBytes() + " bytes");
        }
        if (camera != null && attempt.isCameraEnabled()) {
            attempts.storeCameraMetrics(attempt.getId(), json.writeValueAsString(camera.toMetrics()));
        }
        attempt.markUploaded(clock.instant());
        queue.enqueue(attempt.getId());
        return summary(attempt, null);
    }

    @Transactional(readOnly = true)
    public AttemptDetail get(UUID userId, UUID attemptId) {
        Attempt attempt = owned(userId, attemptId);
        String stage = queue.stageOf(attemptId).orElse(null);
        AttemptDtos.Result result = results.load(attemptId)
                .filter(r -> r.total() != null || r.transcriptText() != null)
                .map(r -> new AttemptDtos.Result(r.total(), properties.scoresBeta(), r.scoringVersion(), r.criteria(), r.priorityFix(),
                        r.transcriptText(), r.words(), r.metrics(), r.evaluation()))
                .orElse(null);
        URI audioUrl = attempt.getAudioKey() != null && attempt.getStatus() != AttemptStatus.CREATED
                ? storage.presignGet(attempt.getAudioKey(), storageProperties.downloadUrlTtl()) : null;
        return new AttemptDetail(summary(attempt, result == null ? null : result.total()), stage, result, audioUrl);
    }

    /** Feeds the "first try vs. now" view (SPEC 6, comparison). */
    @Transactional(readOnly = true)
    public AttemptDtos.Comparison comparison(UUID userId, String questionId) {
        long count = attempts.countByUserIdAndQuestionIdAndStatus(userId, questionId, AttemptStatus.COMPLETED);
        AttemptDetail first = attempts.findFirstByUserIdAndQuestionIdAndStatusOrderByCreatedAtAscIdAsc(userId,
                questionId, AttemptStatus.COMPLETED).map(a -> get(userId, a.getId())).orElse(null);
        AttemptDetail latest = count < 2 ? null
                : attempts.findFirstByUserIdAndQuestionIdAndStatusOrderByCreatedAtDescIdDesc(userId, questionId,
                        AttemptStatus.COMPLETED).map(a -> get(userId, a.getId())).orElse(null);
        return new AttemptDtos.Comparison(questionId, count, first, latest);
    }

    @Transactional(readOnly = true)
    public Page list(UUID userId, String cursor, int limit) {
        int size = Math.max(1, Math.min(limit, 50));
        List<Attempt> page;
        if (cursor == null || cursor.isBlank()) {
            page = attempts.firstPage(userId, Limit.of(size + 1));
        } else {
            Cursor c = Cursor.decode(cursor);
            page = attempts.pageBefore(userId, c.createdAt(), c.id(), Limit.of(size + 1));
        }
        boolean more = page.size() > size;
        List<Attempt> items = more ? page.subList(0, size) : page;
        Map<UUID, BigDecimal> totals = results.totals(items.stream().map(Attempt::getId).toList());
        String next = more ? new Cursor(items.getLast().getCreatedAt(), items.getLast().getId()).encode() : null;
        return new Page(items.stream().map(a -> summary(a, totals.get(a.getId()))).toList(), next);
    }

    /** Deletes the attempt, its results and its recording (SPEC 8); the analysis it used stays used. */
    @Transactional
    public void delete(UUID userId, UUID attemptId) {
        Attempt attempt = owned(userId, attemptId);
        if (attempt.getAudioKey() != null) {
            storage.delete(attempt.getAudioKey());
        }
        boolean counted = COUNTED.contains(attempt.getStatus());
        boolean free = counted && attempt.getQuestionId() != null
                && followUps.releaseFreeAnswer(attemptId, attempt.getQuestionId(), COUNTED);
        attempts.delete(attempt);
        attempts.flush();
        if (counted) {
            deletedUsage.add(userId, LocalDate.ofInstant(attempt.getSubmittedAt(), properties.zone()), free);
        }
        followUps.deleteOrphans(userId);
    }

    private Attempt owned(UUID userId, UUID attemptId) {
        // Another user's attempt is reported as missing, so ids cannot be probed.
        return attempts.findByIdAndUserId(attemptId, userId).orElseThrow(() -> ApiException.notFound("Attempt"));
    }

    /** Whether the answer to a new follow-up question could be analysed right now. */
    @Transactional(readOnly = true)
    public boolean canAnswerFollowUp(UUID userId) {
        return quotaProblem(userId, true).isEmpty();
    }

    /** Only the first answer is free; otherwise one follow-up could be retaken past the free plan's limit. */
    private boolean isFreeFollowUp(Attempt attempt) {
        return attempt.getQuestionId() != null
                && followUps.isUnanswered(attempt.getUserId(), attempt.getQuestionId(), COUNTED);
    }

    private Optional<ApiException> quotaProblem(UUID userId, boolean freeFollowUp) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (user.isGuest() && attempts.countByUserIdAndStatusIn(userId, COUNTED) + deletedUsage.total(userId)
                >= properties.guestScoredAttempts()) {
            return Optional.of(ApiException.forbidden("ACCOUNT_REQUIRED", "Create an account to continue practising"));
        }
        LocalDate day = LocalDate.now(clock.withZone(properties.zone()));
        Instant startOfDay = day.atStartOfDay(properties.zone()).toInstant();
        DeletedUsageStore.Usage deleted = deletedUsage.on(userId, day);
        long today = deleted.analyses()
                + attempts.countByUserIdAndStatusInAndSubmittedAtGreaterThanEqual(userId, COUNTED, startOfDay);
        boolean premium = subscriptions.isPremium(userId);
        // The free plan's limit, which follow-ups do not use up; subscribers only meet the abuse limit (SPEC phase 5).
        int freeLimit = subscriptionProperties.freeDailyAnalyses();
        long free = deleted.freeFollowUps() + followUps.freeAnswersSince(userId, startOfDay, COUNTED);
        if (!premium && !freeFollowUp && freeLimit < properties.dailyAnalysisLimit() && today - free >= freeLimit) {
            return Optional.of(ApiException.forbidden("FREE_LIMIT", "The free plan's daily limit is reached"));
        }
        if (today >= properties.dailyAnalysisLimit()) {
            return Optional.of(ApiException.tooManyRequests("DAILY_LIMIT", "Daily analysis limit reached"));
        }
        return Optional.empty();
    }

    private void validateTarget(UUID userId, CreateAttemptRequest r) {
        switch (r.type()) {
            case READING -> {
                if (r.readingTextId() == null || !readingTexts.existsById(r.readingTextId())) {
                    throw ApiException.badRequest("UNKNOWN_READING_TEXT", "Unknown reading text");
                }
            }
            case INTERVIEW -> {
                if (r.questionId() == null || !questions.findById(r.questionId())
                        .filter(q -> q.getOwnerUserId() == null || q.getOwnerUserId().equals(userId)).isPresent()) {
                    throw ApiException.badRequest("UNKNOWN_QUESTION", "Unknown question");
                }
            }
            case LESSON -> {
                if (r.lessonId() == null || !lessons.exists(r.lessonId())) {
                    throw ApiException.badRequest("UNKNOWN_LESSON", "Unknown lesson");
                }
                if (!lessons.isOpen(userId, r.lessonId())) {
                    throw ApiException.conflict("LESSON_LOCKED", "Finish the previous lesson of this unit first");
                }
            }
        }
    }

    private void validateDuration(CreateAttemptRequest r) {
        int max = switch (r.type()) {
            case READING -> properties.maxReadingMs();
            case INTERVIEW -> properties.maxInterviewMs();
            case LESSON -> lessons.maxDurationMs(r.lessonId());
        };
        if (r.durationMs() < properties.minDurationMs() || r.durationMs() > max) {
            throw ApiException.badRequest("INVALID_DURATION",
                    "Recording must be between " + properties.minDurationMs() + " and " + max + " ms");
        }
    }

    private AttemptCreated created(Attempt attempt) {
        Upload upload = null;
        if (attempt.getStatus() == AttemptStatus.CREATED) {
            Instant expires = clock.instant().plus(storageProperties.uploadUrlTtl());
            upload = new Upload(storage.presignPut(attempt.getAudioKey(), UPLOAD_CONTENT_TYPE,
                    storageProperties.uploadUrlTtl()), "PUT", Map.of("Content-Type", UPLOAD_CONTENT_TYPE), expires);
        }
        return new AttemptCreated(summary(attempt, null), upload);
    }

    static AttemptSummary summary(Attempt a, BigDecimal total) {
        return new AttemptSummary(a.getId(), a.getType(), a.getStatus(), a.getReadingTextId(), a.getQuestionId(),
                a.getLessonId(), a.getSessionId(), a.getDurationMs(), a.isCameraEnabled(), a.getFailureReason(),
                a.getCreatedAt(), a.getCompletedAt(), total);
    }

    record Cursor(Instant createdAt, UUID id) {

        String encode() {
            String raw = createdAt.toEpochMilli() + ":" + createdAt.getNano() + ":" + id;
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        }

        static Cursor decode(String value) {
            try {
                String[] parts = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8).split(":");
                Instant at = Instant.ofEpochMilli(Long.parseLong(parts[0]));
                at = at.plusNanos(Integer.parseInt(parts[1]) - at.getNano());
                return new Cursor(at, UUID.fromString(parts[2]));
            } catch (RuntimeException e) {
                throw ApiException.badRequest("INVALID_CURSOR", "Invalid cursor");
            }
        }
    }
}
