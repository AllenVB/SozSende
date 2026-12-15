package com.prova.analysis;

import com.prova.attempt.Attempt;
import com.prova.scoring.ScoreCard;

/** Called inside the completing transaction, e.g. to update lesson progress. */
public interface AnalysisListener {

    void completed(Attempt attempt, ScoreCard card);
}
