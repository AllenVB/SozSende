package com.prova.audio;

/** Mono samples in [-1, 1]. */
public record PcmAudio(float[] samples, int sampleRate) {

    public long durationMs() {
        return samples.length * 1000L / sampleRate;
    }
}
