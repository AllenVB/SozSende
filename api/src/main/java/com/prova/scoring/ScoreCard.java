package com.prova.scoring;

import java.math.BigDecimal;
import java.util.List;

public record ScoreCard(BigDecimal total, List<CriterionScore> criteria, PriorityFix priorityFix,
        String scoringVersion) {
}
