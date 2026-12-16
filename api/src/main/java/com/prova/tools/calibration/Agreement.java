package com.prova.tools.calibration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * App vs instructor agreement for one criterion (SPEC 12). {@code meanDiff} is app minus the instructors'
 * average, so a positive value means the app scores too high. Correlations are Pearson; null when fewer
 * than three pairs or no variance.
 */
public record Agreement(String criterion, int n, Double meanDiff, Double meanAbsDiff, Double correlation,
        Double raterCorrelation) {

    /** One recording: the app's score and each instructor's score. */
    public record Sample(double app, Map<String, Double> raters) {

        double raterMean() {
            return raters.values().stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        }
    }

    public static Agreement of(String criterion, List<Sample> samples) {
        List<Sample> usable = samples.stream().filter(s -> !s.raters().isEmpty()).toList();
        if (usable.isEmpty()) {
            return new Agreement(criterion, 0, null, null, null, null);
        }
        double[] app = usable.stream().mapToDouble(Sample::app).toArray();
        double[] human = usable.stream().mapToDouble(Sample::raterMean).toArray();
        double diff = 0;
        double absDiff = 0;
        for (int i = 0; i < app.length; i++) {
            diff += app[i] - human[i];
            absDiff += Math.abs(app[i] - human[i]);
        }
        return new Agreement(criterion, usable.size(), round(diff / app.length), round(absDiff / app.length),
                round(pearson(app, human)), round(raterCorrelation(usable)));
    }

    /** Correlation between the first two instructors (by name) on recordings both scored. */
    static Double raterCorrelation(List<Sample> samples) {
        List<String> names = samples.stream().flatMap(s -> s.raters().keySet().stream()).distinct().sorted().toList();
        if (names.size() < 2) {
            return null;
        }
        List<Double> a = new ArrayList<>();
        List<Double> b = new ArrayList<>();
        for (Sample s : samples) {
            Double x = s.raters().get(names.get(0));
            Double y = s.raters().get(names.get(1));
            if (x != null && y != null) {
                a.add(x);
                b.add(y);
            }
        }
        return pearson(a.stream().mapToDouble(Double::doubleValue).toArray(),
                b.stream().mapToDouble(Double::doubleValue).toArray());
    }

    static Double pearson(double[] x, double[] y) {
        int n = x.length;
        if (n < 3) {
            return null;
        }
        double mx = 0;
        double my = 0;
        for (int i = 0; i < n; i++) {
            mx += x[i];
            my += y[i];
        }
        mx /= n;
        my /= n;
        double sxy = 0;
        double sxx = 0;
        double syy = 0;
        for (int i = 0; i < n; i++) {
            sxy += (x[i] - mx) * (y[i] - my);
            sxx += (x[i] - mx) * (x[i] - mx);
            syy += (y[i] - my) * (y[i] - my);
        }
        if (sxx == 0 || syy == 0) {
            return null;
        }
        return sxy / Math.sqrt(sxx * syy);
    }

    private static Double round(Double v) {
        return v == null ? null : Math.round(v * 1000) / 1000.0;
    }
}
