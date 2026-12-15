package com.prova.evaluation;

/** Inputs of the content evaluation (SPEC 5). {@code answer} is untrusted user speech. */
public record EvaluationRequest(String role, String level, String question, String answer) {
}
