package com.prova.evaluation;

import com.prova.scoring.ContentScores;
import java.util.List;

/**
 * Validated evaluation. Only items whose evidence really appears in the answer survive (SPEC 5).
 */
public record EvaluationResult(ContentScores scores, List<Item> strengths, List<Item> improvements,
        String improvedAnswer) {

    public record Item(String text, String evidence) {
    }
}
