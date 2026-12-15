package com.prova.attempt;

/** SPEC 3.3: CREATED → UPLOADED → PROCESSING → COMPLETED | FAILED | INSUFFICIENT_AUDIO. */
public enum AttemptStatus {
    CREATED, UPLOADED, PROCESSING, COMPLETED, FAILED, INSUFFICIENT_AUDIO;

    public boolean isFinal() {
        return this == COMPLETED || this == FAILED || this == INSUFFICIENT_AUDIO;
    }
}
