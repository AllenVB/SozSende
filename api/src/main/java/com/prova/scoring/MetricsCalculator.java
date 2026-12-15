package com.prova.scoring;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Extracts {@link SpeechMetrics} from recognised words and voiced intervals. Pure and deterministic. */
public final class MetricsCalculator {

    /** Ignore this much of a gap at each edge: recogniser word boundaries are not exact. */
    static final long GAP_EDGE_TOLERANCE_MS = 50;

    /** Input of one analysis. {@code expectedText} is only used in reading mode. */
    public record Input(ScoringMode mode, List<Word> words, List<Interval> voiced, String expectedText) {
    }

    private record Token(String text, long startMs, long endMs, Double confidence, boolean fillerSound) {
    }

    private MetricsCalculator() {
    }

    public static SpeechMetrics calculate(Input input, ScoringConfig config) {
        ScoringConfig.Fluency fluency = config.fluency();
        Set<String> fillerSounds = new HashSet<>(fluency.fillerSounds());
        Set<String> fillerWords = new HashSet<>(fluency.fillerWords());
        Set<String> repetitionExceptions = new HashSet<>(fluency.repetitionExceptions());

        List<Token> tokens = expand(input.words(), fillerSounds);
        List<Token> content = tokens.stream().filter(t -> !t.fillerSound()).toList();

        long span = content.isEmpty() ? 0 : content.getLast().endMs() - content.getFirst().startMs();
        int syllables = content.stream().mapToInt(t -> TurkishText.vowelCount(t.text())).sum();
        Double rate = span > 0 ? syllables / (span / 1000.0) : null;
        Double meanConfidence = content.stream().filter(t -> t.confidence() != null)
                .mapToDouble(Token::confidence).average().stream().boxed().findFirst().orElse(null);

        Map<String, Integer> fillerWordCounts = new LinkedHashMap<>();
        for (Token t : content) {
            if (fillerWords.contains(t.text())) {
                fillerWordCounts.merge(t.text(), 1, Integer::sum);
            }
        }

        WordAligner.Alignment alignment = null;
        List<TurkishText.Token> expectedTokens = List.of();
        int[] expectedByContent = new int[0];
        if (input.mode() == ScoringMode.READING && input.expectedText() != null) {
            expectedTokens = TurkishText.tokenize(input.expectedText());
            alignment = WordAligner.align(expectedTokens.stream().map(TurkishText.Token::text).toList(),
                    content.stream().map(Token::text).toList());
            expectedByContent = alignment.expectedIndexByRecognized(content.size());
        }

        int recognizedFillerSounds = tokens.size() - content.size();
        int voicedGapFillers = 0;
        List<SpeechMetrics.Pause> pauses = new ArrayList<>();
        long pauseThresholdMs = Math.round(fluency.longPauseSeconds().get(input.mode()) * 1000);
        int contentIndex = -1;
        for (int i = 0; i < tokens.size(); i++) {
            Token current = tokens.get(i);
            if (!current.fillerSound()) {
                contentIndex++;
            }
            if (i + 1 >= tokens.size()) {
                break;
            }
            Token next = tokens.get(i + 1);
            long gap = next.startMs() - current.endMs();
            if (gap <= 0) {
                continue;
            }
            long voicedInGap = voicedOverlap(input.voiced(), current.endMs() + GAP_EDGE_TOLERANCE_MS,
                    next.startMs() - GAP_EDGE_TOLERANCE_MS);
            if (voicedInGap >= fluency.fillerSoundMinVoicedMs()) {
                // A recogniser dropped an "ııı" here: the gap is voiced, so it is a filler, not a silence.
                voicedGapFillers++;
                continue;
            }
            if (gap > pauseThresholdMs && !current.fillerSound()
                    && !afterPunctuation(expectedTokens, expectedByContent, contentIndex)) {
                pauses.add(new SpeechMetrics.Pause(current.endMs(), gap));
            }
        }

        List<SpeechMetrics.Repetition> repetitions = new ArrayList<>();
        for (int i = 1; i < content.size(); i++) {
            String word = content.get(i).text();
            if (word.equals(content.get(i - 1).text()) && !repetitionExceptions.contains(word)) {
                repetitions.add(new SpeechMetrics.Repetition(word, content.get(i).startMs()));
            }
        }

        long voicedMs = input.voiced() == null ? 0 : input.voiced().stream().mapToLong(Interval::length).sum();
        return new SpeechMetrics(content.size(), span, voicedMs, syllables, rate, meanConfidence,
                recognizedFillerSounds + voicedGapFillers, recognizedFillerSounds, voicedGapFillers,
                Map.copyOf(fillerWordCounts), List.copyOf(pauses), List.copyOf(repetitions), alignment);
    }

    /** "ııııı" → "ı", "hımmm" → "hım": compares elongated filler sounds by their collapsed form. */
    static String collapseRuns(String word) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            if (i == 0 || word.charAt(i) != word.charAt(i - 1)) {
                sb.append(word.charAt(i));
            }
        }
        return sb.toString();
    }

    private static List<Token> expand(List<Word> words, Set<String> fillerSounds) {
        List<Token> tokens = new ArrayList<>();
        for (Word w : words) {
            List<String> parts = TurkishText.words(w.text());
            if (parts.isEmpty()) {
                continue;
            }
            long slice = Math.max(1, (w.endMs() - w.startMs()) / parts.size());
            for (int p = 0; p < parts.size(); p++) {
                long start = w.startMs() + p * slice;
                long end = p == parts.size() - 1 ? w.endMs() : start + slice;
                String text = parts.get(p);
                boolean filler = fillerSounds.contains(collapseRuns(text));
                tokens.add(new Token(text, start, end, w.confidence(), filler));
            }
        }
        return tokens;
    }

    private static long voicedOverlap(List<Interval> voiced, long from, long to) {
        if (voiced == null || to <= from) {
            return 0;
        }
        long total = 0;
        for (Interval v : voiced) {
            total += v.overlap(from, to);
        }
        return total;
    }

    private static boolean afterPunctuation(List<TurkishText.Token> expected, int[] expectedByContent, int contentIndex) {
        if (expected.isEmpty() || contentIndex < 0 || contentIndex >= expectedByContent.length) {
            return false;
        }
        int e = expectedByContent[contentIndex];
        return e >= 0 && expected.get(e).followedByPunctuation();
    }
}
