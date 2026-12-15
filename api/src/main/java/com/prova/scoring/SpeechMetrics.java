package com.prova.scoring;

import java.util.List;
import java.util.Map;

/**
 * Measurements extracted from one recording. Everything the score is computed from, so a stored copy
 * fully explains a score.
 */
public record SpeechMetrics(
        int wordCount,
        long speechSpanMs,
        long voicedMs,
        int syllables,
        Double syllablesPerSecond,
        Double meanConfidence,
        int fillerSounds,
        int fillerSoundsRecognized,
        int fillerSoundsFromVoicedGaps,
        Map<String, Integer> fillerWords,
        List<Pause> longPauses,
        List<Repetition> repetitions,
        WordAligner.Alignment alignment) {

    public record Pause(long startMs, long durationMs) {
    }

    public record Repetition(String word, long atMs) {
    }

    public int fillerWordTotal() {
        return fillerWords.values().stream().mapToInt(Integer::intValue).sum();
    }

    public double spanMinutes() {
        return speechSpanMs / 60_000.0;
    }
}
