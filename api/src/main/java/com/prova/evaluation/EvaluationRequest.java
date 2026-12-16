package com.prova.evaluation;

import java.util.UUID;

/**
 * Inputs of the content evaluation (SPEC 5). {@code answer} is untrusted user speech. {@code attemptId}
 * is only used to book usage costs and is never sent to the provider.
 */
public record EvaluationRequest(UUID attemptId, String role, String level, String question, String answer) {
}
