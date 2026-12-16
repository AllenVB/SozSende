package com.prova.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.scoring.ContentScores;
import java.util.List;
import org.junit.jupiter.api.Test;

class EvidenceFilterTest {

    static final String ANSWER = "Geçen yıl İstanbul'daki ekibimizle müşteri şikâyetlerini %30 azalttık. "
            + "Bunu haftalık toplantılarla yaptık.";

    static EvaluationResult with(String evidence) {
        return new EvaluationResult(new ContentScores(10, 10, 10, 10, 10),
                List.of(new EvaluationResult.Item("Somut sonuç verdin.", evidence)), List.of(), "x");
    }

    @Test
    void shouldKeepEvidenceRegardlessOfCaseAndPunctuation() {
        assertThat(EvidenceFilter.apply(with("istanbul'daki ekibimizle"), ANSWER).strengths()).hasSize(1);
        assertThat(EvidenceFilter.apply(with("HAFTALIK TOPLANTILARLA YAPTIK"), ANSWER).strengths()).hasSize(1);
    }

    @Test
    void shouldDropEvidenceThatIsNotInTheAnswer() {
        assertThat(EvidenceFilter.apply(with("satışları ikiye katladık"), ANSWER).strengths()).isEmpty();
    }

    @Test
    void shouldDropItemsWithoutEvidence() {
        assertThat(EvidenceFilter.apply(with(""), ANSWER).strengths()).isEmpty();
        assertThat(EvidenceFilter.apply(with(null), ANSWER).strengths()).isEmpty();
    }

    @Test
    void shouldUseTurkishDottedAndDotlessI() {
        assertThat(EvidenceFilter.normalize("İSTANBUL IŞIK")).isEqualTo("istanbul ışık");
    }
}
