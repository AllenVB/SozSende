package com.prova.evaluation;

import com.prova.scoring.ContentScores;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;

/**
 * Content evaluation with Claude (SPEC 5): one retry when the reply is unusable, then "not measured".
 * Evidence that is not in the answer is removed later by {@link EvidenceFilter}.
 */
@Slf4j
public class ClaudeAnswerEvaluator implements AnswerEvaluator {

    static final int MAX_ITEMS = 3;

    public interface UsageSink {
        void record(EvaluationRequest request, long inputTokens, long outputTokens);
    }

    private final ClaudeGateway gateway;
    private final String model;
    private final UsageSink usage;

    public ClaudeAnswerEvaluator(ClaudeGateway gateway, String model, UsageSink usage) {
        this.gateway = gateway;
        this.model = model;
        this.usage = usage;
    }

    @Override
    public Optional<EvaluationResult> evaluate(EvaluationRequest request) {
        if (request.answer() == null || request.answer().isBlank()) {
            return Optional.empty();
        }
        String user = EvaluationPrompt.user(request);
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                ClaudeGateway.Reply reply = gateway.evaluate(EvaluationPrompt.SYSTEM, user);
                usage.record(request, reply.inputTokens(), reply.outputTokens());
                if (reply.evaluation() != null && isComplete(reply.evaluation())) {
                    return Optional.of(toResult(reply.evaluation()));
                }
                log.warn("Claude evaluation unusable on try {}", attempt);
            } catch (ClaudeGateway.InvalidReplyException e) {
                log.warn("Claude evaluation did not match the schema on try {}", attempt);
            } catch (ClaudeGateway.UnavailableException e) {
                // Keep the speech score: content stays "not measured" instead of failing the whole analysis,
                // which would run (and bill) the speech-to-text again on every retry.
                log.warn("Claude unavailable on try {}: {}", attempt, e.getCause() == null ? "unknown"
                        : e.getCause().getClass().getSimpleName());
            }
        }
        return Optional.empty();
    }

    private static boolean isComplete(ClaudeEvaluation e) {
        return e.improvedAnswer() != null && e.strengths() != null && e.improvements() != null;
    }

    static EvaluationResult toResult(ClaudeEvaluation e) {
        ContentScores scores = new ContentScores(e.relevance(), e.example(), e.structure(), e.roleFit(),
                e.concision());
        return new EvaluationResult(scores, items(e.strengths()), items(e.improvements()), e.improvedAnswer());
    }

    private static List<EvaluationResult.Item> items(List<ClaudeEvaluation.Item> items) {
        return items.stream().filter(i -> i != null).limit(MAX_ITEMS)
                .map(i -> new EvaluationResult.Item(i.text(), i.evidence())).toList();
    }

    @Override
    public String id() {
        return "claude";
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public String processorName() {
        return "Anthropic (Claude)";
    }

    @Override
    public String promptVersion() {
        return EvaluationPrompt.VERSION;
    }
}
