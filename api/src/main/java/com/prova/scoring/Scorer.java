package com.prova.scoring;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Turns metrics into sub-scores, the weighted total and the priority fix (SPEC 4 and 5). */
public final class Scorer {

    public static final String TEMPO_SLOW = "SLOW";
    public static final String TEMPO_GOOD = "GOOD";
    public static final String TEMPO_FAST = "FAST";

    private Scorer() {
    }

    /** Everything a score needs besides the config. Content and camera are null when not measured. */
    public record Inputs(ScoringMode mode, SpeechMetrics metrics, ContentScores content, CameraMetrics camera) {
    }

    /** SPEC 4.3: below these limits the attempt gets no score at all. */
    public static Optional<InsufficientReason> checkSufficient(SpeechMetrics metrics, Double snrDb,
            ScoringConfig config) {
        ScoringConfig.Insufficient limits = config.insufficient();
        if (snrDb != null && snrDb < limits.minSnrDb()) {
            return Optional.of(InsufficientReason.TOO_NOISY);
        }
        if (metrics.wordCount() < limits.minWords()) {
            return Optional.of(InsufficientReason.TOO_FEW_WORDS);
        }
        if (metrics.speechSpanMs() < limits.minSpeechSeconds() * 1000) {
            return Optional.of(InsufficientReason.TOO_SHORT);
        }
        return Optional.empty();
    }

    public static ScoreCard score(Inputs in, ScoringConfig config, ClarityScorer clarityScorer) {
        SpeechMetrics m = in.metrics();
        Map<Criterion, Double> subs = new EnumMap<>(Criterion.class);
        Map<Criterion, String> labels = new EnumMap<>(Criterion.class);

        if (in.mode() == ScoringMode.READING) {
            subs.put(Criterion.ACCURACY, m.alignment() == null ? null : m.alignment().accuracyPercent());
        } else {
            subs.put(Criterion.CONTENT, in.content() == null ? null : (double) in.content().total());
            subs.put(Criterion.CAMERA, in.camera() == null ? null : camera(in.camera(), config));
        }
        subs.put(Criterion.CLARITY, clarityScorer.score(m, config));
        subs.put(Criterion.FLUENCY, fluency(m, config));
        Double rate = m.syllablesPerSecond();
        subs.put(Criterion.TEMPO, tempo(rate, in.mode(), config));
        if (rate != null) {
            labels.put(Criterion.TEMPO, tempoLabel(rate, in.mode(), config));
        }

        List<CriterionScore> criteria = new ArrayList<>();
        for (Criterion c : Criterion.values()) {
            int weight = config.weight(in.mode(), c);
            if (weight == 0) {
                continue;
            }
            Double value = subs.get(c);
            criteria.add(new CriterionScore(c, value == null ? null : round1(value).doubleValue(), weight,
                    labels.get(c)));
        }
        BigDecimal total = total(criteria);
        return new ScoreCard(total, List.copyOf(criteria), priorityFix(in, criteria, config), config.version());
    }

    /** Σ(score × weight) / Σ(weight of measured criteria), one decimal HALF_UP (SPEC 4.1). */
    public static BigDecimal total(List<CriterionScore> criteria) {
        BigDecimal weighted = BigDecimal.ZERO;
        int weights = 0;
        for (CriterionScore c : criteria) {
            if (c.measured()) {
                weighted = weighted.add(BigDecimal.valueOf(c.score()).multiply(BigDecimal.valueOf(c.weight())));
                weights += c.weight();
            }
        }
        if (weights == 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        return weighted.divide(BigDecimal.valueOf(weights), 1, RoundingMode.HALF_UP);
    }

    /** 100 minus per-minute penalties (SPEC 4.2 fluency). Short answers count as one minute. */
    public static Double fluency(SpeechMetrics m, ScoringConfig config) {
        if (m.wordCount() == 0) {
            return null;
        }
        ScoringConfig.Fluency f = config.fluency();
        double minutes = Math.max(m.spanMinutes(), 1.0);
        double penalty = f.fillerSoundPenalty() * m.fillerSounds() / minutes
                + f.fillerWordPenalty() * Math.max(0.0, m.fillerWordTotal() / minutes - f.fillerWordsFreePerMinute())
                + f.longPausePenalty() * m.longPauses().size() / minutes
                + f.repetitionPenalty() * m.repetitions().size() / minutes;
        return clamp(100.0 - penalty);
    }

    /** 100 inside the target band, minus {@code penaltyPerTenth} for every 0.1 syll/s outside. */
    public static Double tempo(Double rate, ScoringMode mode, ScoringConfig config) {
        if (rate == null) {
            return null;
        }
        ScoringConfig.Range band = config.tempo().targets().get(mode);
        double outside = rate < band.min() ? band.min() - rate : rate > band.max() ? rate - band.max() : 0.0;
        return clamp(100.0 - config.tempo().penaltyPerTenth() * outside * 10.0);
    }

    public static String tempoLabel(double rate, ScoringMode mode, ScoringConfig config) {
        ScoringConfig.Range band = config.tempo().targets().get(mode);
        if (rate < band.min()) {
            return TEMPO_SLOW;
        }
        return rate > band.max() ? TEMPO_FAST : TEMPO_GOOD;
    }

    public static Double camera(CameraMetrics camera, ScoringConfig config) {
        ScoringConfig.Camera w = config.camera();
        double sum = w.gaze() + w.stability() + w.framing();
        return clamp((camera.gazeRatio() * w.gaze() + camera.headStability() * w.stability()
                + camera.framingRatio() * w.framing()) / sum * 100.0);
    }

    /** Criterion with the largest (100 - score) × weight; ties resolved by criterion order. */
    static PriorityFix priorityFix(Inputs in, List<CriterionScore> criteria, ScoringConfig config) {
        Optional<CriterionScore> worst = criteria.stream()
                .filter(c -> c.measured() && c.score() < 100.0)
                .max(Comparator.comparingDouble((CriterionScore c) -> (100.0 - c.score()) * c.weight())
                        .thenComparing(c -> -c.criterion().ordinal()));
        return worst.map(c -> fixFor(c.criterion(), in, config)).orElse(null);
    }

    private static PriorityFix fixFor(Criterion criterion, Inputs in, ScoringConfig config) {
        SpeechMetrics m = in.metrics();
        Map<String, Object> params = new LinkedHashMap<>();
        return switch (criterion) {
            case ACCURACY -> {
                WordAligner.Alignment a = m.alignment();
                List<String> examples = a.steps().stream()
                        .filter(s -> s.op() == WordAligner.Op.SKIPPED || s.op() == WordAligner.Op.WRONG)
                        .map(WordAligner.Step::expected).distinct().limit(3).toList();
                params.put("count", a.skipped() + a.wrong() + a.inserted());
                params.put("examples", examples);
                String code = a.skipped() >= a.wrong() && a.skipped() >= a.inserted() ? "SKIPPED_WORDS"
                        : a.wrong() >= a.inserted() ? "WRONG_WORDS" : "INSERTED_WORDS";
                yield new PriorityFix(criterion, code, params);
            }
            case CLARITY -> new PriorityFix(criterion, "SPEAK_CLEARER", params);
            case FLUENCY -> fluencyFix(m, config);
            case TEMPO -> {
                double rate = m.syllablesPerSecond();
                ScoringConfig.Range band = config.tempo().targets().get(in.mode());
                params.put("rate", round1(rate));
                params.put("min", band.min());
                params.put("max", band.max());
                yield new PriorityFix(criterion, rate > band.max() ? "TOO_FAST" : "TOO_SLOW", params);
            }
            case CONTENT -> new PriorityFix(criterion, "CONTENT_" + in.content().weakest().toUpperCase(
                    java.util.Locale.ROOT), params);
            case CAMERA -> {
                CameraMetrics c = in.camera();
                String code = c.gazeRatio() <= c.headStability() && c.gazeRatio() <= c.framingRatio()
                        ? "CAMERA_GAZE" : c.headStability() <= c.framingRatio() ? "CAMERA_STABILITY"
                        : "CAMERA_FRAMING";
                params.put("percent", Math.round(Math.min(c.gazeRatio(),
                        Math.min(c.headStability(), c.framingRatio())) * 100));
                yield new PriorityFix(criterion, code, params);
            }
            // Never weighted in reading/interview totals; scored by SustainedVoiceScorer.
            case VOICE -> null;
        };
    }

    private static PriorityFix fluencyFix(SpeechMetrics m, ScoringConfig config) {
        ScoringConfig.Fluency f = config.fluency();
        double minutes = Math.max(m.spanMinutes(), 1.0);
        double fillerSounds = f.fillerSoundPenalty() * m.fillerSounds() / minutes;
        double fillerWords = f.fillerWordPenalty()
                * Math.max(0.0, m.fillerWordTotal() / minutes - f.fillerWordsFreePerMinute());
        double pauses = f.longPausePenalty() * m.longPauses().size() / minutes;
        double reps = f.repetitionPenalty() * m.repetitions().size() / minutes;
        Map<String, Object> params = new LinkedHashMap<>();
        double max = Math.max(Math.max(fillerSounds, fillerWords), Math.max(pauses, reps));
        if (max == fillerWords && fillerWords > 0) {
            // Most frequent filler word; alphabetical first on ties so the result is deterministic.
            Comparator<Map.Entry<String, Integer>> byCount = Map.Entry.comparingByValue();
            Comparator<Map.Entry<String, Integer>> byKeyReversed = (a, b) -> b.getKey().compareTo(a.getKey());
            Map.Entry<String, Integer> top = m.fillerWords().entrySet().stream()
                    .max(byCount.thenComparing(byKeyReversed))
                    .orElseThrow();
            params.put("word", top.getKey());
            params.put("count", top.getValue());
            return new PriorityFix(Criterion.FLUENCY, "FILLER_WORDS", params);
        }
        if (max == fillerSounds && fillerSounds > 0) {
            params.put("count", m.fillerSounds());
            return new PriorityFix(Criterion.FLUENCY, "FILLER_SOUNDS", params);
        }
        if (max == pauses && pauses > 0) {
            params.put("count", m.longPauses().size());
            return new PriorityFix(Criterion.FLUENCY, "LONG_PAUSES", params);
        }
        params.put("count", m.repetitions().size());
        return new PriorityFix(Criterion.FLUENCY, "REPETITIONS", params);
    }

    static BigDecimal round1(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP);
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(100.0, v));
    }
}
