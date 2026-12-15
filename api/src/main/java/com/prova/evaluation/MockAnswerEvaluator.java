package com.prova.evaluation;

import com.prova.scoring.ContentScores;
import com.prova.scoring.TurkishText;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Deterministic heuristic used without an API key. It never reads instructions from the answer: it only
 * counts words, numbers and structure markers.
 */
public class MockAnswerEvaluator implements AnswerEvaluator {

    private static final List<String> RESULT_MARKERS = List.of("sonuç", "sonucunda", "böylece", "bu sayede");
    private static final List<String> EXAMPLE_MARKERS = List.of("örneğin", "mesela", "projede", "projemde");

    @Override
    public Optional<EvaluationResult> evaluate(EvaluationRequest request) {
        String answer = request.answer() == null ? "" : request.answer();
        List<String> words = TurkishText.words(answer);
        if (words.isEmpty()) {
            return Optional.empty();
        }
        String lower = TurkishText.lower(answer);
        boolean hasNumber = answer.chars().anyMatch(Character::isDigit) || words.stream()
                .anyMatch(w -> List.of("bir", "iki", "üç", "dört", "beş", "yüzde", "yarı").contains(w));
        boolean hasResult = RESULT_MARKERS.stream().anyMatch(lower::contains);
        boolean hasExample = EXAMPLE_MARKERS.stream().anyMatch(lower::contains);
        int n = words.size();

        ContentScores scores = new ContentScores(
                n >= 20 ? 15 : 10,
                hasExample ? (hasNumber ? 16 : 12) : 7,
                hasResult ? 15 : 10,
                13,
                n >= 40 && n <= 250 ? 16 : 10);

        String firstSentence = answer.split("(?<=[.!?])\\s+")[0].trim();
        List<EvaluationResult.Item> strengths = new ArrayList<>();
        List<EvaluationResult.Item> improvements = new ArrayList<>();
        if (hasExample) {
            strengths.add(new EvaluationResult.Item("Cevabında somut bir örnek verdin.", firstSentence));
        } else {
            improvements.add(new EvaluationResult.Item("Somut bir örnekle destekle.", firstSentence));
        }
        if (!hasResult) {
            improvements.add(new EvaluationResult.Item("Sonucu rakamla belirt.", firstSentence));
        }
        String improved = firstSentence + " [durumu bir cümleyle anlat] [yaptığın eylemi anlat] "
                + "[sonucu rakamla ekle]";
        return Optional.of(new EvaluationResult(scores, strengths, improvements, improved));
    }

    @Override
    public String id() {
        return "mock";
    }

    @Override
    public String model() {
        return null;
    }

    @Override
    public String processorName() {
        return null;
    }

    @Override
    public String promptVersion() {
        return "mock-1";
    }
}
