package com.prova.consent;

public enum ConsentType {
    /** Sending recordings to speech recognition and transcripts to the AI evaluator (SPEC 8). */
    AUDIO_PROCESSING,
    /** Sending a pasted job posting to the AI model to generate interview questions. */
    JOB_POSTING
}
