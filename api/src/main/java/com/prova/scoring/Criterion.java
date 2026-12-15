package com.prova.scoring;

public enum Criterion {
    ACCURACY, CONTENT, CLARITY, FLUENCY, TEMPO, CAMERA;

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
