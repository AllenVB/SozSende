package com.prova.scoring;

/**
 * Sub-score of one criterion. {@code score} is null when the criterion was not measured: it is then
 * excluded from the denominator, never counted as 0 (SPEC 4.1). {@code label} carries the tempo band.
 */
public record CriterionScore(Criterion criterion, Double score, int weight, String label) {

    public boolean measured() {
        return score != null;
    }
}
