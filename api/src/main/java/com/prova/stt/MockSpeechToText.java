package com.prova.stt;

import com.prova.scoring.Interval;
import com.prova.scoring.TurkishText;
import com.prova.scoring.Word;
import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic stand-in for a recogniser: lays the hint text (or a canned answer) over the voiced
 * parts of the recording. Silence yields no words, so silent recordings are rejected like in production.
 */
public class MockSpeechToText implements SpeechToTextProvider {

    static final String CANNED_ANSWER = "Merhaba, ben yazılım geliştirme alanında üç yıldır çalışıyorum. "
            + "Son projemde yani ekibimle birlikte ödeme sistemini yeniden tasarladık ve hata oranını "
            + "yarı yarıya düşürdük. Bu deneyim bana planlı çalışmayı ve iletişimi öğretti.";
    static final long MIN_MS_PER_WORD = 300;
    static final double CONFIDENCE = 0.92;

    @Override
    public Transcript transcribe(SttRequest request) {
        List<Interval> voiced = request.features().voiced();
        long voicedMs = voiced.stream().mapToLong(Interval::length).sum();
        String source = request.hintText() != null && !request.hintText().isBlank() ? request.hintText()
                : CANNED_ANSWER;
        String[] all = source.trim().split("\\s+");
        int count = (int) Math.min(all.length, voicedMs / MIN_MS_PER_WORD);
        if (count == 0) {
            return new Transcript("", List.of(), id(), request.features().durationMs());
        }
        String[] chosen = java.util.Arrays.copyOf(all, count);
        int[] weights = new int[count];
        int total = 0;
        for (int i = 0; i < count; i++) {
            weights[i] = Math.max(1, TurkishText.syllables(chosen[i]));
            total += weights[i];
        }

        List<Word> words = new ArrayList<>();
        double cursor = 0;
        for (int i = 0; i < count; i++) {
            double length = (double) voicedMs * weights[i] / total;
            long start = toAbsolute(voiced, cursor);
            long end = toAbsolute(voiced, cursor + length * 0.85);
            words.add(new Word(chosen[i], start, Math.max(end, start + 1), CONFIDENCE));
            cursor += length;
        }
        return new Transcript(String.join(" ", chosen), List.copyOf(words), id(), request.features().durationMs());
    }

    /** Maps a position on the concatenated voiced timeline back to recording time. */
    private static long toAbsolute(List<Interval> voiced, double offset) {
        double remaining = offset;
        for (Interval v : voiced) {
            if (remaining <= v.length()) {
                return v.startMs() + Math.round(remaining);
            }
            remaining -= v.length();
        }
        return voiced.getLast().endMs();
    }

    @Override
    public String id() {
        return "mock";
    }

    @Override
    public String processorName() {
        return null;
    }
}
