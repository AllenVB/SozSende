package com.prova.consent;

public enum ConsentType {
    /** Sending recordings to speech recognition and transcripts to the AI evaluator (SPEC 8). */
    AUDIO_PROCESSING,
    /** Sending a pasted job posting to the AI model to generate interview questions. */
    JOB_POSTING,
    /** Sending a pasted CV, without contact details, to the AI model to generate interview questions. */
    CV,
    /** Sending an answer's transcript to the AI model so the interviewer can ask about it. */
    FOLLOW_UP
}
