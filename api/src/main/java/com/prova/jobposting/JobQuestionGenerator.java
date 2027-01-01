package com.prova.jobposting;

import java.util.List;

/** Turns a pasted job posting or CV into interview questions. The text is untrusted data, never instructions. */
public interface JobQuestionGenerator {

    record GeneratedQuestion(String text, List<String> expectedPoints) {
    }

    /**
     * @throws com.prova.evaluation.ClaudeGateway.UnavailableException when the service cannot be reached now
     */
    List<GeneratedQuestion> generate(QuestionSource source, String text);

    /** Name of the external processor for the consent screen; null when none. */
    String processorName();
}
