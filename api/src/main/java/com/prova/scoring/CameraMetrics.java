package com.prova.scoring;

/**
 * On-device camera measurements, each a ratio in [0, 1] (SPEC 4.2 camera). {@code smileRatio} is shown
 * to the user but never scored.
 */
public record CameraMetrics(double gazeRatio, double headStability, double framingRatio, Double smileRatio) {

    public CameraMetrics {
        gazeRatio = clamp(gazeRatio);
        headStability = clamp(headStability);
        framingRatio = clamp(framingRatio);
    }

    private static double clamp(double v) {
        return Double.isNaN(v) ? 0.0 : Math.max(0.0, Math.min(1.0, v));
    }
}
