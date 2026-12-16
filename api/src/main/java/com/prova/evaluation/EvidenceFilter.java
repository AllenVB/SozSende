package com.prova.evaluation;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/** Drops feedback items whose quoted evidence does not appear in the answer (SPEC 5). */
public final class EvidenceFilter {

    private static final Locale TR = Locale.forLanguageTag("tr");

    private EvidenceFilter() {
    }

    public static EvaluationResult apply(EvaluationResult result, String answer) {
        if (result == null) {
            return null;
        }
        String haystack = normalize(answer);
        return new EvaluationResult(result.scores(), keep(result.strengths(), haystack),
                keep(result.improvements(), haystack), result.improvedAnswer());
    }

    private static List<EvaluationResult.Item> keep(List<EvaluationResult.Item> items, String haystack) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
                .filter(i -> i != null && i.text() != null && !i.text().isBlank())
                .filter(i -> {
                    String needle = normalize(i.evidence());
                    return !needle.isEmpty() && haystack.contains(needle);
                })
                .toList();
    }

    /** Lower case (Turkish rules), no punctuation, no circumflex, single spaces. */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String lower = text.toLowerCase(TR);
        String folded = Normalizer.normalize(lower, Normalizer.Form.NFC)
                .replace('â', 'a').replace('î', 'i').replace('û', 'u');
        return folded.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
