package com.prova.tools.calibration;

import com.prova.audio.AudioConverter;
import com.prova.audio.AudioFeatures;
import com.prova.audio.VoiceActivityDetector;
import com.prova.audio.WavReader;
import com.prova.evaluation.AnswerEvaluator;
import com.prova.evaluation.EvaluationRequest;
import com.prova.evaluation.EvaluationResult;
import com.prova.evaluation.EvidenceFilter;
import com.prova.scoring.ClarityScorer;
import com.prova.scoring.InsufficientReason;
import com.prova.scoring.MetricsCalculator;
import com.prova.scoring.ScoreCard;
import com.prova.scoring.Scorer;
import com.prova.scoring.ScoringConfig;
import com.prova.scoring.ScoringMode;
import com.prova.scoring.SpeechMetrics;
import com.prova.stt.SpeechToTextProvider;
import com.prova.stt.SttRequest;
import com.prova.stt.Transcript;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The analysis pipeline's scoring steps without the database: convert → VAD → STT → metrics →
 * sufficiency → AI content → score. Same building blocks as {@code AnalysisPipeline} (no camera).
 */
public class AppScorer {

    public sealed interface Outcome {
    }

    public record Scored(ScoreCard card) implements Outcome {
    }

    public record Insufficient(InsufficientReason reason) implements Outcome {
    }

    private final AudioConverter converter;
    private final SpeechToTextProvider stt;
    private final String locale;
    private final AnswerEvaluator evaluator;
    private final ScoringConfig config;
    private final ClarityScorer clarity;

    public AppScorer(AudioConverter converter, SpeechToTextProvider stt, String locale, AnswerEvaluator evaluator,
            ScoringConfig config, ClarityScorer clarity) {
        this.converter = converter;
        this.stt = stt;
        this.locale = locale;
        this.evaluator = evaluator;
        this.config = config;
        this.clarity = clarity;
    }

    /** {@code expectedText} for reading; {@code question} (with role and level) for interview answers. */
    public Outcome score(Path audio, ScoringMode mode, String expectedText, String question, String role,
            String level) throws IOException {
        Path work = Files.createTempDirectory("prova-calibration");
        try {
            Path wav = converter.toWav16kMono(audio, work);
            AudioFeatures features = VoiceActivityDetector.analyze(WavReader.read(wav));
            Transcript transcript = stt.transcribe(new SttRequest(wav, locale, expectedText, features));
            SpeechMetrics metrics = MetricsCalculator.calculate(new MetricsCalculator.Input(mode, transcript.words(),
                    features.voiced(), expectedText), config);
            Optional<InsufficientReason> insufficient = Scorer.checkSufficient(metrics, features.snrDb(), config);
            if (insufficient.isPresent()) {
                return new Insufficient(insufficient.get());
            }
            EvaluationResult evaluation = question == null ? null
                    : evaluator.evaluate(new EvaluationRequest(null, role, level, question, transcript.text()))
                            .map(e -> EvidenceFilter.apply(e, transcript.text())).orElse(null);
            return new Scored(Scorer.score(new Scorer.Inputs(mode, metrics,
                    evaluation == null ? null : evaluation.scores(), null), config, clarity));
        } finally {
            try (Stream<Path> paths = Files.walk(work)) {
                paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }
}
