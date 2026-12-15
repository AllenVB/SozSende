package com.prova.scoring;

/** Mean recogniser confidence mapped linearly: zeroAt → 0, fullAt → 100. */
public final class ConfidenceClarityScorer implements ClarityScorer {

    @Override
    public Double score(SpeechMetrics metrics, ScoringConfig config) {
        Double mean = metrics.meanConfidence();
        if (mean == null) {
            return null;
        }
        double zero = config.clarity().zeroAt();
        double full = config.clarity().fullAt();
        if (mean <= zero) {
            return 0.0;
        }
        if (mean >= full) {
            return 100.0;
        }
        return (mean - zero) / (full - zero) * 100.0;
    }
}
