package com.prova.analysis;

import com.prova.attempt.Attempt;
import com.prova.attempt.AttemptRepository;
import com.prova.audio.AudioConverter;
import com.prova.audio.AudioFeatures;
import com.prova.audio.VoiceActivityDetector;
import com.prova.audio.WavReader;
import com.prova.evaluation.AnswerEvaluator;
import com.prova.evaluation.EvaluationRequest;
import com.prova.evaluation.EvaluationResult;
import com.prova.evaluation.EvidenceFilter;
import com.prova.scoring.CameraMetrics;
import com.prova.scoring.ClarityScorer;
import com.prova.scoring.InsufficientReason;
import com.prova.scoring.MetricsCalculator;
import com.prova.scoring.Scorer;
import com.prova.scoring.ScoreCard;
import com.prova.scoring.ScoringConfig;
import com.prova.scoring.SpeechMetrics;
import com.prova.scoring.SustainedVoiceScorer;
import com.prova.storage.ObjectStorage;
import com.prova.stt.SpeechToTextProvider;
import com.prova.stt.SttProperties;
import com.prova.stt.SttRequest;
import com.prova.stt.Transcript;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs one analysis: convert → VAD → STT → metrics → sufficiency → (AI content) → score (SPEC 3.4).
 * Logs ids only, never audio, transcripts or e-mail (SPEC 8).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnalysisPipeline {

    private final AttemptRepository attempts;
    private final PlanResolver planResolver;
    private final ObjectStorage storage;
    private final AudioConverter converter;
    private final SpeechToTextProvider stt;
    private final SttProperties sttProperties;
    private final AnswerEvaluator evaluator;
    private final ScoringConfig scoringConfig;
    private final ClarityScorer clarityScorer;
    private final ResultStore results;
    private final JobQueue queue;
    private final TransactionTemplate tx;
    private final JsonMapper json;
    private final Clock clock;
    private final java.util.List<AnalysisListener> listeners;

    public void process(JobQueue.Job job) throws IOException {
        Attempt attempt = attempts.findById(job.attemptId()).orElse(null);
        if (attempt == null || attempt.getStatus().isFinal()) {
            return;
        }
        tx.executeWithoutResult(s -> attempts.findById(attempt.getId()).ifPresent(Attempt::markProcessing));
        AnalysisPlan plan = planResolver.resolve(attempt);

        Path workDir = Files.createTempDirectory("prova-" + attempt.getId());
        try {
            queue.stage(job.id(), "CONVERTING");
            Path original = workDir.resolve("input.m4a");
            storage.download(attempt.getAudioKey(), original);
            Path wav = converter.toWav16kMono(original, workDir);
            AudioFeatures features = VoiceActivityDetector.analyze(WavReader.read(wav));
            if (plan.sustainedVoice()) {
                finishSustainedVoice(job, attempt, features);
                return;
            }

            queue.stage(job.id(), "TRANSCRIBING");
            Transcript transcript = stt.transcribe(new SttRequest(wav, sttProperties.locale(), plan.expectedText(),
                    features));

            queue.stage(job.id(), "SCORING");
            SpeechMetrics metrics = MetricsCalculator.calculate(new MetricsCalculator.Input(plan.mode(),
                    transcript.words(), features.voiced(), plan.expectedText()), scoringConfig);
            Optional<InsufficientReason> insufficient = Scorer.checkSufficient(metrics, features.snrDb(),
                    scoringConfig);
            if (insufficient.isPresent()) {
                tx.executeWithoutResult(s -> {
                    results.saveTranscript(attempt.getId(), transcript);
                    attempts.findById(attempt.getId()).ifPresent(a -> a.insufficient(insufficient.get().name(),
                            clock.instant()));
                    queue.done(job.id());
                });
                log.info("Attempt {} insufficient: {}", attempt.getId(), insufficient.get());
                return;
            }

            EvaluationResult evaluation = null;
            if (plan.evaluateContent()) {
                // Saved before the slow content evaluation: the interviewer's follow-up only needs the text.
                tx.executeWithoutResult(s -> {
                    if (attempts.existsById(attempt.getId())) {
                        results.saveTranscript(attempt.getId(), transcript);
                    }
                });
                queue.stage(job.id(), "EVALUATING");
                evaluation = evaluator.evaluate(new EvaluationRequest(attempt.getId(), plan.role(), plan.level(),
                        plan.question(), transcript.text())).map(e -> EvidenceFilter.apply(e, transcript.text()))
                        .orElse(null);
            }
            CameraMetrics camera = loadCamera(attempt.getId());
            ScoreCard card = Scorer.score(new Scorer.Inputs(plan.mode(), metrics,
                    evaluation == null ? null : evaluation.scores(), camera), scoringConfig, clarityScorer);

            EvaluationResult finalEvaluation = evaluation;
            tx.executeWithoutResult(s -> {
                results.saveTranscript(attempt.getId(), transcript);
                results.saveMetrics(attempt.getId(), metrics, features.snrDb(), camera);
                results.saveScore(attempt.getId(), card);
                if (finalEvaluation != null) {
                    results.saveEvaluation(attempt.getId(), finalEvaluation, evaluator.id(), evaluator.model(),
                            evaluator.promptVersion());
                }
                recordUsage(attempt.getId(), transcript);
                Attempt fresh = attempts.findById(attempt.getId()).orElseThrow();
                fresh.complete(clock.instant());
                listeners.forEach(l -> l.completed(fresh, card));
                queue.done(job.id());
            });
            log.info("Attempt {} completed, scoring {}", attempt.getId(), card.scoringVersion());
        } finally {
            deleteQuietly(workDir);
        }
    }

    /** Unit 1 lessons: no transcript, no AI; the score comes from the signal (SPEC 7). */
    private void finishSustainedVoice(JobQueue.Job job, Attempt attempt, AudioFeatures features) {
        queue.stage(job.id(), "SCORING");
        if (features.snrDb() != null && features.snrDb() < scoringConfig.insufficient().minSnrDb()) {
            markInsufficient(job, attempt, InsufficientReason.TOO_NOISY);
            return;
        }
        if (features.longestVoicedMs() < SustainedVoiceScorer.MIN_VOICED_MS) {
            markInsufficient(job, attempt, InsufficientReason.TOO_SHORT);
            return;
        }
        ScoreCard card = SustainedVoiceScorer.score(features.longestVoicedMs(), features.loudnessVariation(),
                scoringConfig);
        tx.executeWithoutResult(s -> {
            results.saveScore(attempt.getId(), card);
            Attempt fresh = attempts.findById(attempt.getId()).orElseThrow();
            fresh.complete(clock.instant());
            listeners.forEach(l -> l.completed(fresh, card));
            queue.done(job.id());
        });
        log.info("Attempt {} completed (sustained voice), scoring {}", attempt.getId(), card.scoringVersion());
    }

    private void markInsufficient(JobQueue.Job job, Attempt attempt, InsufficientReason reason) {
        tx.executeWithoutResult(s -> {
            attempts.findById(attempt.getId()).ifPresent(a -> a.insufficient(reason.name(), clock.instant()));
            queue.done(job.id());
        });
        log.info("Attempt {} insufficient: {}", attempt.getId(), reason);
    }

    private CameraMetrics loadCamera(UUID attemptId) {
        String raw = attempts.cameraMetricsJson(attemptId);
        return raw == null ? null : json.readValue(raw, CameraMetrics.class);
    }

    private void recordUsage(UUID attemptId, Transcript transcript) {
        if (!"mock".equals(transcript.provider()) && sttProperties.azure() != null) {
            double hours = transcript.billedMs() / 3_600_000.0;
            results.saveUsage(attemptId, transcript.provider(), transcript.billedMs() / 1000.0,
                    hours * sttProperties.azure().pricePerHourUsd());
        }
    }

    private static void deleteQuietly(Path dir) {
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            log.warn("Could not delete work dir: {}", e.getClass().getSimpleName());
        }
    }
}
