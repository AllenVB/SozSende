package com.prova.tools.calibration;

import com.prova.scoring.Criterion;
import com.prova.scoring.ScoringMode;
import java.util.Map;

/** One instructor's scores for one recording; a criterion the instructor left blank is absent. */
public record RatingRow(String file, ScoringMode mode, String reference, String rater, Double total,
        Map<Criterion, Double> criteria) {
}
