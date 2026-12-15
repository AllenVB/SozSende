package com.prova.scoring;

/** Half-open time interval in milliseconds. */
public record Interval(long startMs, long endMs) {

    public long length() {
        return Math.max(0, endMs - startMs);
    }

    /** Length of the overlap with [from, to). */
    public long overlap(long from, long to) {
        return Math.max(0, Math.min(endMs, to) - Math.max(startMs, from));
    }
}
