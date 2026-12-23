package com.prova.jobposting;

import java.util.List;

/** Turns a pasted job posting into interview questions. The posting is untrusted data, never instructions. */
public interface JobQuestionGenerator {

    record GeneratedQuestion(String text, List<String> expectedPoints) {
    }

    /**
     * @throws com.prova.evaluation.ClaudeGateway.UnavailableException when the service cannot be reached now
     */
    List<GeneratedQuestion> generate(String posting);

    /** Name of the external processor for the consent screen; null when none. */
    String processorName();
}
