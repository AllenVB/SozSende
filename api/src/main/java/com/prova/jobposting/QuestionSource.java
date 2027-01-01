package com.prova.jobposting;

import com.prova.consent.ConsentType;

/** The text a user pastes to get their own questions; the name is stored in {@code questions.source}. */
public enum QuestionSource {
    JOB_POSTING(ConsentType.JOB_POSTING, "JOB_POSTING", "JOB_QUESTIONS_FAILED"),
    CV(ConsentType.CV, "CV", "CV_QUESTIONS_FAILED");

    private final ConsentType consent;
    private final String codePrefix;
    private final String failedCode;

    QuestionSource(ConsentType consent, String codePrefix, String failedCode) {
        this.consent = consent;
        this.codePrefix = codePrefix;
        this.failedCode = failedCode;
    }

    ConsentType consent() {
        return consent;
    }

    /** Problem codes of the length and daily limits, for example {@code CV_TOO_SHORT}. */
    String code(String problem) {
        return codePrefix + "_" + problem;
    }

    String failedCode() {
        return failedCode;
    }
}
