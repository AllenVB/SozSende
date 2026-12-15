package com.prova.scoring;

import java.util.List;
import java.util.Map;

/**
 * All weights and thresholds (SPEC 4). Loaded from {@code scoring/scoring-v*.json}; every stored score
 * records {@link #version()} so old results stay explainable after the numbers are tuned.
 */
public record ScoringConfig(
        String version,
        Map<ScoringMode, Map<Criterion, Integer>> weights,
        Clarity clarity,
        Fluency fluency,
        Tempo tempo,
        Insufficient insufficient,
        Camera camera,
        SustainedVoice sustainedVoice,
        int lessonPassScore) {

    public record Clarity(double zeroAt, double fullAt) {
    }

    public record Fluency(
            double fillerSoundPenalty,
            double fillerWordsFreePerMinute,
            double fillerWordPenalty,
            double longPausePenalty,
            Map<ScoringMode, Double> longPauseSeconds,
            double repetitionPenalty,
            long fillerSoundMinVoicedMs,
            List<String> fillerWords,
            List<String> fillerSounds,
            List<String> repetitionExceptions) {
    }

    public record Range(double min, double max) {
    }

    public record Tempo(Map<ScoringMode, Range> targets, double penaltyPerTenth) {
    }

    public record Insufficient(double minSpeechSeconds, int minWords, double minSnrDb) {
    }

    public record Camera(int gaze, int stability, int framing) {
    }

    /** Lesson unit 1 ("sabit aaa"): no words, scored from voiced duration and loudness stability. */
    public record SustainedVoice(double targetSeconds, double maxCoefficientOfVariation) {
    }

    public int weight(ScoringMode mode, Criterion criterion) {
        Map<Criterion, Integer> table = weights.get(mode);
        return table == null ? 0 : table.getOrDefault(criterion, 0);
    }
}
