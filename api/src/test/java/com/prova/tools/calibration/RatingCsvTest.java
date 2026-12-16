package com.prova.tools.calibration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.prova.scoring.Criterion;
import com.prova.scoring.ScoringMode;
import java.util.List;
import org.junit.jupiter.api.Test;

class RatingCsvTest {

    @Test
    void shouldReadCommaFileWithBlankScores() {
        List<RatingRow> rows = RatingCsv.parse(List.of(
                "file,mode,reference,rater,total,accuracy,clarity,fluency,tempo,content",
                "a.m4a,READING,rt-1-01,ayse,80,90,75,,70,",
                "b.m4a,interview,q-hr-01,mehmet,65,,60,70,80,55"));

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).mode()).isEqualTo(ScoringMode.READING);
        assertThat(rows.get(0).criteria()).containsOnlyKeys(Criterion.ACCURACY, Criterion.CLARITY, Criterion.TEMPO);
        assertThat(rows.get(1).mode()).isEqualTo(ScoringMode.INTERVIEW);
        assertThat(rows.get(1).criteria()).containsEntry(Criterion.CONTENT, 55.0);
    }

    @Test
    void shouldReadExcelSemicolonFileWithDecimalCommaAndBom() {
        List<RatingRow> rows = RatingCsv.parse(List.of(
                "﻿file;mode;reference;rater;total;clarity",
                "a.m4a;READING;rt-1-01;ayse;72,5;68,5"));

        assertThat(rows.get(0).total()).isEqualTo(72.5);
        assertThat(rows.get(0).criteria()).containsEntry(Criterion.CLARITY, 68.5);
    }

    @Test
    void shouldRejectMissingColumnsBadModesAndOutOfRangeScores() {
        assertThatThrownBy(() -> RatingCsv.parse(List.of("file,mode,rater", "a,READING,x")))
                .hasMessageContaining("reference");
        assertThatThrownBy(() -> RatingCsv.parse(List.of("file,mode,reference,rater", "a,SINGING,r,x")))
                .hasMessageContaining("Line 2");
        assertThatThrownBy(() -> RatingCsv.parse(List.of("file,mode,reference,rater,total", "a,READING,r,x,120")))
                .hasMessageContaining("0-100");
    }
}
