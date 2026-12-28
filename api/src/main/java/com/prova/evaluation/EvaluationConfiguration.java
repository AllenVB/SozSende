package com.prova.evaluation;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.prova.analysis.ResultStore;
import com.prova.followup.ClaudeFollowUpGenerator;
import com.prova.followup.FollowUpGenerator;
import com.prova.followup.FollowUpProperties;
import com.prova.followup.MockFollowUpGenerator;
import com.prova.jobposting.ClaudeJobQuestionGenerator;
import com.prova.jobposting.JobQuestionGenerator;
import com.prova.jobposting.MockJobQuestionGenerator;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EvaluationConfiguration {

    @ConfigurationProperties(prefix = "prova.evaluator")
    public record EvaluatorProperties(@DefaultValue("mock") String provider, Claude claude) {

        /** Prices are per million tokens, used only for the internal cost estimate (usage_costs). */
        public record Claude(String apiKey, @DefaultValue("claude-opus-5-5") String model,
                @DefaultValue("8000") long maxTokens, @DefaultValue("true") boolean fallbacks,
                @DefaultValue("medium") String effort, @DefaultValue("60s") Duration timeout,
                @DefaultValue("4.0") double inputPricePerMillionUsd,
                @DefaultValue("20.0") double outputPricePerMillionUsd) {
        }
    }

    @Bean
    AnswerEvaluator answerEvaluator(EvaluatorProperties properties, ResultStore results) {
        return switch (properties.provider()) {
            case "mock" -> new MockAnswerEvaluator();
            case "claude" -> claude(properties.claude(), results);
            default -> throw new IllegalStateException("Unknown PROVA_EVALUATOR_PROVIDER: " + properties.provider());
        };
    }

    @Bean
    JobQuestionGenerator jobQuestionGenerator(EvaluatorProperties properties) {
        return switch (properties.provider()) {
            case "mock" -> new MockJobQuestionGenerator();
            case "claude" -> new ClaudeJobQuestionGenerator(structured(properties.claude(),
                    properties.claude() == null ? null : properties.claude().timeout(),
                    properties.claude() == null ? 0 : properties.claude().maxTokens(),
                    properties.claude() == null ? null : properties.claude().effort()));
            default -> throw new IllegalStateException("Unknown PROVA_EVALUATOR_PROVIDER: " + properties.provider());
        };
    }

    @Bean
    FollowUpGenerator followUpGenerator(EvaluatorProperties properties, FollowUpProperties followUps,
            ResultStore results) {
        return switch (properties.provider()) {
            case "mock" -> new MockFollowUpGenerator();
            case "claude" -> new ClaudeFollowUpGenerator(structured(properties.claude(), followUps.timeout(),
                    followUps.maxTokens(), followUps.effort()), (attemptId, in, out) ->
                            results.saveUsage(attemptId, "claude", in + out, cost(properties.claude(), in, out)));
            default -> throw new IllegalStateException("Unknown PROVA_EVALUATOR_PROVIDER: " + properties.provider());
        };
    }

    private static ClaudeStructuredCall structured(EvaluatorProperties.Claude c, Duration timeout, long maxTokens,
            String effort) {
        return new ClaudeStructuredCall(client(c, timeout), c.model(), maxTokens, c.fallbacks(), effort);
    }

    private static AnthropicClient client(EvaluatorProperties.Claude c, Duration timeout) {
        if (c == null || c.apiKey() == null || c.apiKey().isBlank()) {
            throw new IllegalStateException("PROVA_EVALUATOR_PROVIDER=claude needs ANTHROPIC_API_KEY");
        }
        return AnthropicOkHttpClient.builder().apiKey(c.apiKey()).timeout(timeout).build();
    }

    private static double cost(EvaluatorProperties.Claude c, long in, long out) {
        return in / 1e6 * c.inputPricePerMillionUsd() + out / 1e6 * c.outputPricePerMillionUsd();
    }

    private static AnswerEvaluator claude(EvaluatorProperties.Claude c, ResultStore results) {
        AnthropicClient client = client(c, c == null ? null : c.timeout());
        ClaudeGateway gateway = new AnthropicClaudeGateway(client, c.model(), c.maxTokens(), c.fallbacks(),
                c.effort());
        return new ClaudeAnswerEvaluator(gateway, c.model(), (request, in, out) -> {
            if (request.attemptId() != null) {
                results.saveUsage(request.attemptId(), "claude", in + out, cost(c, in, out));
            }
        });
    }
}
