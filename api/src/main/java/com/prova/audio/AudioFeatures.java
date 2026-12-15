package com.prova.audio;

import com.prova.scoring.Interval;
import java.util.List;

/**
 * Signal-level facts about a recording. {@code snrDb} is null when no voiced audio was found;
 * {@code longestVoicedMs} and {@code loudnessVariation} feed the sustained-voice lesson.
 */
public record AudioFeatures(long durationMs, List<Interval> voiced, Double snrDb, long longestVoicedMs,
        Double loudnessVariation) {

    public long voicedMs() {
        return voiced.stream().mapToLong(Interval::length).sum();
    }
}
