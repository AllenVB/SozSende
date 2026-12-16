package com.prova.tools.calibration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AgreementTest {

    @Test
    void shouldReportSignedAndAbsoluteDifferenceAgainstRaterAverage() {
        Agreement a = Agreement.of("CLARITY", List.of(
                new Agreement.Sample(80, Map.of("a", 70.0, "b", 80.0)),
                new Agreement.Sample(60, Map.of("a", 70.0, "b", 70.0)),
                new Agreement.Sample(90, Map.of("a", 85.0, "b", 85.0))));

        // diffs: +5, -10, +5
        assertThat(a.n()).isEqualTo(3);
        assertThat(a.meanDiff()).isEqualTo(0.0);
        assertThat(a.meanAbsDiff()).isCloseTo(6.667, within(0.001));
    }

    @Test
    void shouldGivePerfectCorrelationForLinearAgreement() {
        double[] x = {50, 60, 70, 80};
        double[] y = {55, 65, 75, 85};

        assertThat(Agreement.pearson(x, y)).isCloseTo(1.0, within(1e-9));
        assertThat(Agreement.pearson(x, new double[] {80, 70, 60, 50})).isCloseTo(-1.0, within(1e-9));
    }

    @Test
    void shouldLeaveCorrelationEmptyWithTooFewPairsOrNoVariance() {
        assertThat(Agreement.pearson(new double[] {1, 2}, new double[] {1, 2})).isNull();
        assertThat(Agreement.pearson(new double[] {70, 70, 70}, new double[] {60, 70, 80})).isNull();
    }

    @Test
    void shouldCorrelateTheTwoInstructorsOnSharedRecordings() {
        Agreement a = Agreement.of("TOTAL", List.of(
                new Agreement.Sample(70, Map.of("ayse", 60.0, "mehmet", 62.0)),
                new Agreement.Sample(70, Map.of("ayse", 70.0, "mehmet", 72.0)),
                new Agreement.Sample(70, Map.of("ayse", 80.0, "mehmet", 82.0)),
                new Agreement.Sample(70, Map.of("ayse", 90.0))));

        assertThat(a.raterCorrelation()).isEqualTo(1.0);
        assertThat(a.correlation()).isNull();
    }
}
