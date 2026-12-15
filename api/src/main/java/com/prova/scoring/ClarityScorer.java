package com.prova.scoring;

/**
 * Approximate intelligibility, not a pronunciation measure (SPEC 4.2). Kept behind an interface so a
 * phoneme-level model can replace it later.
 */
public interface ClarityScorer {

    /** 0-100, or null when it cannot be measured. */
    Double score(SpeechMetrics metrics, ScoringConfig config);
}
