package com.prova.scoring;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scores the "sabit aaa" lessons (SPEC 7, unit 1) from the signal alone: how long the longest unbroken
 * voiced stretch lasted against the target, and how steady its loudness was. No words are involved.
 */
public final class SustainedVoiceScorer {

    static final double DURATION_SHARE = 0.6;
    static final double STABILITY_SHARE = 0.4;
    /** Below this stability sub-score the steadiness tip is shown instead of the duration tip. */
    static final double STEADY_ENOUGH = 80;
    /** Shorter than this is not a sustained sound at all. */
    public static final long MIN_VOICED_MS = 1_000;

    private SustainedVoiceScorer() {
    }

    public static double durationScore(long longestVoicedMs, ScoringConfig.SustainedVoice config) {
        return Math.min(1.0, longestVoicedMs / 1000.0 / config.targetSeconds()) * 100;
    }

    /** {@code variation} is the coefficient of variation of frame loudness; null means unknown → 0. */
    public static double stabilityScore(Double variation, ScoringConfig.SustainedVoice config) {
        if (variation == null) {
            return 0;
        }
        return Math.clamp(1 - variation / config.maxCoefficientOfVariation(), 0.0, 1.0) * 100;
    }

    public static ScoreCard score(long longestVoicedMs, Double variation, ScoringConfig config) {
        ScoringConfig.SustainedVoice sv = config.sustainedVoice();
        double duration = durationScore(longestVoicedMs, sv);
        double stability = stabilityScore(variation, sv);
        double value = DURATION_SHARE * duration + STABILITY_SHARE * stability;
        BigDecimal total = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP);
        CriterionScore criterion = new CriterionScore(Criterion.VOICE, total.doubleValue(), 100, null);
        return new ScoreCard(total, List.of(criterion), fix(longestVoicedMs, duration, stability, sv),
                config.version());
    }

    private static PriorityFix fix(long longestVoicedMs, double duration, double stability,
            ScoringConfig.SustainedVoice sv) {
        Map<String, Object> params = new LinkedHashMap<>();
        if (duration < 100) {
            params.put("seconds", BigDecimal.valueOf(longestVoicedMs / 1000.0).setScale(1, RoundingMode.HALF_UP)
                    .doubleValue());
            params.put("target", sv.targetSeconds());
            return new PriorityFix(Criterion.VOICE, "VOICE_SHORT", params);
        }
        if (stability < STEADY_ENOUGH) {
            return new PriorityFix(Criterion.VOICE, "VOICE_UNSTEADY", params);
        }
        return null;
    }
}
