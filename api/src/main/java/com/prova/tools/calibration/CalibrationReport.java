package com.prova.tools.calibration;

import com.prova.scoring.Criterion;
import com.prova.scoring.CriterionScore;
import com.prova.scoring.ScoreCard;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Pairs app scores with instructor rows and formats the per-criterion table. */
public final class CalibrationReport {

    /** Suggested bar for dropping the "beta" label; a team decision, see docs/SCORING.md. */
    static final double TARGET_CORRELATION = 0.7;
    static final double TARGET_ABS_DIFF = 10.0;

    private CalibrationReport() {
    }

    /** {@code scores} by file name; files the app could not score (insufficient, error) are absent. */
    public static List<Agreement> compare(List<RatingRow> ratings, Map<String, ScoreCard> scores) {
        List<String> keys = new ArrayList<>();
        keys.add("TOTAL");
        for (Criterion c : Criterion.values()) {
            keys.add(c.name());
        }
        List<Agreement> out = new ArrayList<>();
        for (String key : keys) {
            Map<String, Agreement.Sample> byFile = new LinkedHashMap<>();
            for (RatingRow r : ratings) {
                ScoreCard card = scores.get(r.file());
                Double app = card == null ? null : appScore(card, key);
                Double human = "TOTAL".equals(key) ? r.total() : r.criteria().get(Criterion.valueOf(key));
                if (app == null || human == null) {
                    continue;
                }
                byFile.computeIfAbsent(r.file(), f -> new Agreement.Sample(app, new LinkedHashMap<>()))
                        .raters().put(r.rater(), human);
            }
            if (!byFile.isEmpty()) {
                out.add(Agreement.of(key, List.copyOf(byFile.values())));
            }
        }
        return out;
    }

    static Double appScore(ScoreCard card, String key) {
        if ("TOTAL".equals(key)) {
            return card.total() == null ? null : card.total().doubleValue();
        }
        return card.criteria().stream().filter(c -> c.criterion().name().equals(key)).findFirst()
                .map(CriterionScore::score).orElse(null);
    }

    public static String format(List<Agreement> rows, int recordings, int scored, String scoringVersion) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "Recordings: %d, scored by the app: %d, scoring version: %s%n%n",
                recordings, scored, Objects.requireNonNullElse(scoringVersion, "-")));
        sb.append(String.format(Locale.ROOT, "%-10s %4s %10s %10s %8s %10s  %s%n", "criterion", "n", "mean diff",
                "mean |d|", "r", "raters r", "meets target"));
        for (Agreement a : rows) {
            boolean meets = a.correlation() != null && a.correlation() >= TARGET_CORRELATION
                    && a.meanAbsDiff() != null && a.meanAbsDiff() <= TARGET_ABS_DIFF;
            sb.append(String.format(Locale.ROOT, "%-10s %4d %10s %10s %8s %10s  %s%n", a.criterion(), a.n(),
                    fmt(a.meanDiff()), fmt(a.meanAbsDiff()), fmt(a.correlation()), fmt(a.raterCorrelation()),
                    a.n() < 30 ? "need >= 30" : meets ? "yes" : "no"));
        }
        sb.append(String.format(Locale.ROOT,
                "%nmean diff = app - instructors' average (positive: app too high). Target: r >= %.1f and "
                        + "mean |d| <= %.0f on >= 30 recordings.%n", TARGET_CORRELATION, TARGET_ABS_DIFF));
        return sb.toString();
    }

    private static String fmt(Double v) {
        return v == null ? "-" : String.format(Locale.ROOT, "%.2f", v);
    }
}
