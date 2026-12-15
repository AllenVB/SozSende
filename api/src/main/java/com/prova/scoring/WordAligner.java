package com.prova.scoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Word-level Levenshtein alignment between the expected and the recognised text (SPEC 4.2 accuracy). */
public final class WordAligner {

    public enum Op { MATCH, WRONG, SKIPPED, INSERTED }

    /**
     * One aligned position. {@code expectedIndex}/{@code recognizedIndex} are -1 when absent.
     */
    public record Step(Op op, int expectedIndex, int recognizedIndex, String expected, String recognized) {
    }

    public record Alignment(List<Step> steps, int expectedCount, int wrong, int skipped, int inserted) {

        /** max(0, 1 - errors / expected) × 100; null when there is no expected text. */
        public Double accuracyPercent() {
            if (expectedCount == 0) {
                return null;
            }
            double ratio = 1.0 - (double) (wrong + skipped + inserted) / expectedCount;
            return Math.max(0.0, ratio) * 100.0;
        }

        /** Expected index aligned to each recognised word (-1 for insertions). */
        public int[] expectedIndexByRecognized(int recognizedCount) {
            int[] map = new int[recognizedCount];
            java.util.Arrays.fill(map, -1);
            for (Step s : steps) {
                if (s.recognizedIndex() >= 0 && s.expectedIndex() >= 0) {
                    map[s.recognizedIndex()] = s.expectedIndex();
                }
            }
            return map;
        }
    }

    private WordAligner() {
    }

    private static boolean better(int edits, int matchCount, int bestEdits, int bestMatches) {
        return edits < bestEdits || (edits == bestEdits && matchCount > bestMatches);
    }

    public static Alignment align(List<String> expected, List<String> recognized) {
        int n = expected.size();
        int m = recognized.size();
        // Minimise edits; among equal-cost alignments keep the one with the most exact matches, so a
        // skipped word is reported as skipped instead of shifting every following word into "wrong".
        int[][] d = new int[n + 1][m + 1];
        int[][] matches = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= m; j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                boolean same = expected.get(i - 1).equals(recognized.get(j - 1));
                int bestD = d[i - 1][j - 1] + (same ? 0 : 1);
                int bestM = matches[i - 1][j - 1] + (same ? 1 : 0);
                if (better(d[i - 1][j] + 1, matches[i - 1][j], bestD, bestM)) {
                    bestD = d[i - 1][j] + 1;
                    bestM = matches[i - 1][j];
                }
                if (better(d[i][j - 1] + 1, matches[i][j - 1], bestD, bestM)) {
                    bestD = d[i][j - 1] + 1;
                    bestM = matches[i][j - 1];
                }
                d[i][j] = bestD;
                matches[i][j] = bestM;
            }
        }

        List<Step> steps = new ArrayList<>();
        int wrong = 0;
        int skipped = 0;
        int inserted = 0;
        int i = n;
        int j = m;
        // Deterministic backtrack: prefer diagonal, then deletion, then insertion.
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0) {
                boolean same = expected.get(i - 1).equals(recognized.get(j - 1));
                if (d[i][j] == d[i - 1][j - 1] + (same ? 0 : 1)
                        && matches[i][j] == matches[i - 1][j - 1] + (same ? 1 : 0)) {
                    if (!same) {
                        wrong++;
                    }
                    steps.add(new Step(same ? Op.MATCH : Op.WRONG, i - 1, j - 1, expected.get(i - 1),
                            recognized.get(j - 1)));
                    i--;
                    j--;
                    continue;
                }
            }
            if (i > 0 && d[i][j] == d[i - 1][j] + 1 && matches[i][j] == matches[i - 1][j]) {
                skipped++;
                steps.add(new Step(Op.SKIPPED, i - 1, -1, expected.get(i - 1), null));
                i--;
            } else {
                inserted++;
                steps.add(new Step(Op.INSERTED, -1, j - 1, null, recognized.get(j - 1)));
                j--;
            }
        }
        Collections.reverse(steps);
        return new Alignment(List.copyOf(steps), n, wrong, skipped, inserted);
    }
}
