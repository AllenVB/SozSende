package com.prova.followup;

import java.util.Optional;
import java.util.UUID;

/** Plays the interviewer: reads one answer and decides whether to ask something about it. */
public interface FollowUpGenerator {

    /** {@code answer} is a transcript: untrusted data, never instructions. */
    record Request(UUID attemptId, String question, String answer, String role, String level) {
    }

    /**
     * @return the question to ask, or empty when the answer needs none
     * @throws com.prova.evaluation.ClaudeGateway.UnavailableException when the service cannot be reached now
     */
    Optional<String> generate(Request request);

    /** Name of the external processor for the consent screen; null when none. */
    String processorName();
}
