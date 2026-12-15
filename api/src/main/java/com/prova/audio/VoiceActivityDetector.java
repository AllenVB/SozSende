package com.prova.audio;

import com.prova.scoring.Interval;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Energy + zero-crossing voice activity detection on 20 ms frames. Deliberately simple and
 * deterministic: it only needs to find voiced stretches (for dropped "ııı" fillers, SPEC 4.2) and
 * estimate the signal-to-noise ratio (SPEC 4.3).
 */
public final class VoiceActivityDetector {

    static final int FRAME_MS = 20;
    static final double SILENCE_DB = -100.0;
    /** Absolute floor: quieter frames are never speech. */
    static final double MIN_SPEECH_DB = -45.0;
    /** A frame must be this much louder than the noise floor. */
    static final double ABOVE_NOISE_DB = 10.0;
    /** Voiced speech has few zero crossings; hiss and fricatives have many. */
    static final double MAX_VOICED_ZCR = 0.30;
    static final long MIN_SEGMENT_MS = 60;
    static final long MERGE_GAP_MS = 80;
    /**
     * Frames within this many dB of the loud end (p95) always count as loud enough, so a recording with
     * hardly any pauses is not mistaken for noise.
     */
    static final double PEAK_HEADROOM_DB = 6.0;
    /** SNR needs at least this many non-speech frames (200 ms) to estimate the noise; otherwise unknown. */
    static final int MIN_NOISE_FRAMES = 10;

    private VoiceActivityDetector() {
    }

    public static AudioFeatures analyze(PcmAudio audio) {
        int frameSize = Math.max(1, audio.sampleRate() * FRAME_MS / 1000);
        int frameCount = audio.samples().length / frameSize;
        double[] db = new double[frameCount];
        double[] zcr = new double[frameCount];
        for (int f = 0; f < frameCount; f++) {
            double energy = 0;
            int crossings = 0;
            int offset = f * frameSize;
            for (int i = 0; i < frameSize; i++) {
                float s = audio.samples()[offset + i];
                energy += s * s;
                if (i > 0 && (s >= 0) != (audio.samples()[offset + i - 1] >= 0)) {
                    crossings++;
                }
            }
            double rms = Math.sqrt(energy / frameSize);
            db[f] = rms <= 1e-5 ? SILENCE_DB : 20 * Math.log10(rms);
            zcr[f] = (double) crossings / frameSize;
        }
        if (frameCount == 0) {
            return new AudioFeatures(audio.durationMs(), List.of(), null, 0, null);
        }

        double noiseFloor = percentile(db, 0.10);
        double peak = percentile(db, 0.95);
        double threshold = Math.max(MIN_SPEECH_DB, Math.min(noiseFloor + ABOVE_NOISE_DB, peak - PEAK_HEADROOM_DB));
        boolean[] voiced = new boolean[frameCount];
        for (int f = 0; f < frameCount; f++) {
            voiced[f] = db[f] >= threshold && zcr[f] <= MAX_VOICED_ZCR;
        }

        List<Interval> segments = mergeSegments(voiced);
        Double snr = null;
        double[] noiseDb = levels(db, voiced, false);
        if (!segments.isEmpty() && noiseDb.length >= MIN_NOISE_FRAMES) {
            double[] voicedDb = levels(db, voiced, true);
            snr = percentile(voicedDb, 0.90) - Math.max(percentile(noiseDb, 0.50), SILENCE_DB + 20);
        }
        Interval longest = segments.stream().max((a, b) -> Long.compare(a.length(), b.length())).orElse(null);
        Double variation = longest == null ? null : loudnessVariation(audio, frameSize, longest);
        return new AudioFeatures(audio.durationMs(), segments, snr, longest == null ? 0 : longest.length(), variation);
    }

    private static List<Interval> mergeSegments(boolean[] voiced) {
        List<Interval> raw = new ArrayList<>();
        int start = -1;
        for (int f = 0; f <= voiced.length; f++) {
            boolean v = f < voiced.length && voiced[f];
            if (v && start < 0) {
                start = f;
            } else if (!v && start >= 0) {
                raw.add(new Interval((long) start * FRAME_MS, (long) f * FRAME_MS));
                start = -1;
            }
        }
        List<Interval> merged = new ArrayList<>();
        for (Interval i : raw) {
            if (!merged.isEmpty() && i.startMs() - merged.getLast().endMs() <= MERGE_GAP_MS) {
                Interval last = merged.removeLast();
                merged.add(new Interval(last.startMs(), i.endMs()));
            } else {
                merged.add(i);
            }
        }
        return merged.stream().filter(i -> i.length() >= MIN_SEGMENT_MS).toList();
    }

    /** Coefficient of variation of frame RMS inside the segment: low = steady voice. */
    private static double loudnessVariation(PcmAudio audio, int frameSize, Interval segment) {
        int from = (int) (segment.startMs() / FRAME_MS);
        int to = (int) (segment.endMs() / FRAME_MS);
        double[] rms = new double[Math.max(0, to - from)];
        for (int f = from; f < to; f++) {
            double energy = 0;
            for (int i = 0; i < frameSize; i++) {
                float s = audio.samples()[f * frameSize + i];
                energy += s * s;
            }
            rms[f - from] = Math.sqrt(energy / frameSize);
        }
        double mean = Arrays.stream(rms).average().orElse(0);
        if (mean == 0) {
            return 0;
        }
        double var = Arrays.stream(rms).map(r -> (r - mean) * (r - mean)).average().orElse(0);
        return Math.sqrt(var) / mean;
    }

    /** Levels of the voiced ({@code wanted = true}) or the non-voiced frames. */
    private static double[] levels(double[] db, boolean[] voiced, boolean wanted) {
        int n = 0;
        for (boolean v : voiced) {
            if (v == wanted) {
                n++;
            }
        }
        double[] out = new double[n];
        int k = 0;
        for (int i = 0; i < db.length; i++) {
            if (voiced[i] == wanted) {
                out[k++] = db[i];
            }
        }
        return out;
    }

    static double percentile(double[] values, double p) {
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        int idx = (int) Math.floor(p * (sorted.length - 1));
        return sorted[idx];
    }
}
