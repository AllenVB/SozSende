package com.prova.scoring;

/**
 * A recognised word with timing. {@code confidence} is null when the provider does not report one.
 */
public record Word(String text, long startMs, long endMs, Double confidence) {

    public long durationMs() {
        return endMs - startMs;
    }
}
