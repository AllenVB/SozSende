package com.prova.scoring;

public enum Criterion {
    ACCURACY, CONTENT, CLARITY, FLUENCY, TEMPO, CAMERA,
    /** Sustained-voice lessons only (unit 1); never part of reading or interview totals. */
    VOICE;

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
