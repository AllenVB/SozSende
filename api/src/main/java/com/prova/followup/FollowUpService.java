package com.prova.followup;

import com.prova.analysis.ProfileLookup;
import com.prova.attempt.Attempt;
import com.prova.attempt.AttemptRepository;
import com.prova.attempt.AttemptService;
import com.prova.attempt.AttemptStatus;
import com.prova.attempt.AttemptType;
import com.prova.common.ApiException;
import com.prova.consent.ConsentService;
import com.prova.consent.ConsentType;
import com.prova.content.ContentService.QuestionDto;
import com.prova.evaluation.ClaudeGateway;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Decides what the interviewer says after an answer. The phone polls while the recording is being transcribed;
 * the AI call runs outside any transaction and at most once per answer.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FollowUpService {

    static final int MIN_CHARS = 10;
    static final int MAX_CHARS = 250;
    private static final String GENERATING = "GENERATING";

    /** PENDING: ask again shortly. REPEAT: the answer was not understood. NONE: go on to the next question. */
    public enum Status {
        PENDING, READY, REPEAT, NONE
    }

    public record FollowUp(Status status, QuestionDto question) {

        static FollowUp of(Status status) {
            return new FollowUp(status, null);
        }
    }

    private final FollowUpGenerator generator;
    private final FollowUpStore store;
    private final AttemptRepository attempts;
    private final AttemptService attemptService;
    private final ConsentService consents;
    private final ProfileLookup profiles;
    private final FollowUpProperties properties;
    private final Clock clock;

    public FollowUp next(UUID userId, UUID attemptId) {
        Attempt attempt = attempts.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> ApiException.notFound("Attempt"));
        if (attempt.getType() != AttemptType.INTERVIEW) {
            throw ApiException.badRequest("NOT_AN_INTERVIEW", "Only interview answers have follow-ups");
        }
        consents.requireActive(userId, ConsentType.FOLLOW_UP);
        Optional<FollowUpStore.Decision> decided = store.decision(attemptId);
        if (decided.isPresent()) {
            return resolve(decided.get());
        }
        if (attempt.getStatus() == AttemptStatus.INSUFFICIENT_AUDIO) {
            return FollowUp.of(Status.REPEAT);
        }
        if (attempt.getStatus() == AttemptStatus.CREATED || attempt.getStatus() == AttemptStatus.FAILED) {
            return FollowUp.of(Status.NONE);
        }
        FollowUpStore.Answer answer = store.answer(attemptId).orElse(null);
        if (answer == null) {
            return FollowUp.of(attempt.getStatus().isFinal() ? Status.NONE : Status.PENDING);
        }
        if (answer.meanConfidence() != null && answer.meanConfidence() < properties.minConfidence()) {
            return FollowUp.of(Status.REPEAT);
        }
        FollowUpStore.Asked asked = store.asked(attempt.getQuestionId());
        // Without quota the answer to the follow-up could not be analysed, so it is not asked at all.
        if (asked.depth() >= properties.maxDepth() || !attemptService.canAnswerFollowUp(userId)) {
            return FollowUp.of(Status.NONE);
        }
        if (!store.claim(attemptId, GENERATING, clock.instant())) {
            return store.decision(attemptId).map(this::resolve).orElse(FollowUp.of(Status.NONE));
        }
        return generate(userId, attemptId, asked, answer.text());
    }

    private FollowUp generate(UUID userId, UUID attemptId, FollowUpStore.Asked asked, String answer) {
        ProfileLookup.RoleLevel profile = profiles.find(userId);
        boolean saved = false;
        try {
            Optional<String> text = generator.generate(new FollowUpGenerator.Request(attemptId, asked.text(), answer,
                    profile.role() != null ? profile.role() : asked.role(),
                    profile.level() != null ? profile.level() : "JUNIOR")).flatMap(FollowUpService::usable);
            if (text.isEmpty()) {
                return FollowUp.of(Status.NONE);
            }
            QuestionDto question = store.save(userId, attemptId, asked, text.get(), Status.READY.name(),
                    clock.instant());
            saved = true;
            return new FollowUp(Status.READY, question);
        } catch (ClaudeGateway.UnavailableException e) {
            log.warn("Follow-up for attempt {} skipped: service unavailable", attemptId);
            return FollowUp.of(Status.NONE);
        } finally {
            if (!saved) {
                store.close(attemptId, Status.NONE.name());
            }
        }
    }

    private FollowUp resolve(FollowUpStore.Decision d) {
        if (d.question() != null) {
            return new FollowUp(Status.READY, d.question());
        }
        // A claim outliving the AI timeout belongs to a crashed request; the interview must not hang on it.
        boolean running = GENERATING.equals(d.status())
                && clock.instant().isBefore(d.createdAt().plus(properties.timeout().multipliedBy(2)));
        return FollowUp.of(running ? Status.PENDING : Status.NONE);
    }

    /** Model output is untrusted: one bounded sentence that is a question, or nothing. */
    static Optional<String> usable(String raw) {
        String text = raw == null ? "" : raw.strip().replaceAll("\\s+", " ");
        return text.length() >= MIN_CHARS && text.length() <= MAX_CHARS && text.endsWith("?") ? Optional.of(text)
                : Optional.empty();
    }
}
