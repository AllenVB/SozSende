package com.prova.tools.calibration;

import com.prova.scoring.Criterion;
import com.prova.scoring.ScoringMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Instructor scores, one row per recording and instructor:
 * {@code file,mode,reference,rater,total,accuracy,clarity,fluency,tempo,content}. {@code mode} is READING
 * (reference = reading text id) or INTERVIEW (reference = question id). Score columns are optional and may
 * be blank; "," or ";" separators and a decimal comma are accepted (Excel tr-TR).
 */
public final class RatingCsv {

    static final List<String> REQUIRED = List.of("file", "mode", "reference", "rater");

    private RatingCsv() {
    }

    public static List<RatingRow> parse(List<String> lines) {
        List<String> content = lines.stream().map(l -> l.replace("﻿", "")).filter(l -> !l.isBlank()).toList();
        if (content.isEmpty()) {
            throw new IllegalArgumentException("CSV is empty");
        }
        String header = content.get(0);
        String sep = header.contains(";") ? ";" : ",";
        String[] names = header.split(sep, -1);
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < names.length; i++) {
            index.put(names[i].trim().toLowerCase(Locale.ROOT), i);
        }
        for (String required : REQUIRED) {
            if (!index.containsKey(required)) {
                throw new IllegalArgumentException("CSV header is missing column: " + required);
            }
        }
        List<RatingRow> rows = new ArrayList<>();
        for (int line = 1; line < content.size(); line++) {
            String[] cells = content.get(line).split(sep, -1);
            int lineNo = line + 1;
            Map<Criterion, Double> criteria = new EnumMap<>(Criterion.class);
            for (Criterion c : Criterion.values()) {
                Double v = number(cells, index.get(c.name().toLowerCase(Locale.ROOT)), lineNo);
                if (v != null) {
                    criteria.put(c, v);
                }
            }
            rows.add(new RatingRow(cell(cells, index.get("file")), mode(cell(cells, index.get("mode")), lineNo),
                    cell(cells, index.get("reference")), cell(cells, index.get("rater")),
                    number(cells, index.get("total"), lineNo), criteria));
        }
        return rows;
    }

    private static String cell(String[] cells, Integer i) {
        return i == null || i >= cells.length ? "" : cells[i].trim();
    }

    private static Double number(String[] cells, Integer i, int lineNo) {
        String raw = cell(cells, i).replace(',', '.');
        if (raw.isEmpty()) {
            return null;
        }
        try {
            double v = Double.parseDouble(raw);
            if (v < 0 || v > 100) {
                throw new IllegalArgumentException("Line " + lineNo + ": score out of 0-100: " + raw);
            }
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Line " + lineNo + ": not a number: " + raw, e);
        }
    }

    private static ScoringMode mode(String raw, int lineNo) {
        try {
            return ScoringMode.valueOf(raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Line " + lineNo + ": mode must be READING or INTERVIEW", e);
        }
    }
}
