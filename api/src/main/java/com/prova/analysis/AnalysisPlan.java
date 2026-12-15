package com.prova.analysis;

import com.prova.scoring.ScoringMode;

/**
 * How one attempt is analysed. {@code expectedText} is the text to read (reading mode);
 * {@code question} non-null means the content is evaluated by the AI.
 */
public record AnalysisPlan(ScoringMode mode, String expectedText, String question, String role, String level,
        boolean sustainedVoice) {

    public boolean evaluateContent() {
        return question != null;
    }
}
