package com.prova.evaluation;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.prova.analysis.ResultStore;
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
            case "claude" -> {
                var c = properties.claude();
                if (c == null || c.apiKey() == null || c.apiKey().isBlank()) {
                    throw new IllegalStateException("PROVA_EVALUATOR_PROVIDER=claude needs ANTHROPIC_API_KEY");
                }
                AnthropicClient client = AnthropicOkHttpClient.builder().apiKey(c.apiKey()).timeout(c.timeout())
                        .build();
                yield new ClaudeJobQuestionGenerator(client, c.model(), c.maxTokens(), c.fallbacks(), c.effort());
            }
            default -> throw new IllegalStateException("Unknown PROVA_EVALUATOR_PROVIDER: " + properties.provider());
        };
    }

    private static AnswerEvaluator claude(EvaluatorProperties.Claude c, ResultStore results) {
        if (c == null || c.apiKey() == null || c.apiKey().isBlank()) {
            throw new IllegalStateException("PROVA_EVALUATOR_PROVIDER=claude needs ANTHROPIC_API_KEY");
        }
        AnthropicClient client = AnthropicOkHttpClient.builder().apiKey(c.apiKey()).timeout(c.timeout()).build();
        ClaudeGateway gateway = new AnthropicClaudeGateway(client, c.model(), c.maxTokens(), c.fallbacks(),
                c.effort());
        return new ClaudeAnswerEvaluator(gateway, c.model(), (request, in, out) -> {
            if (request.attemptId() != null) {
                double cost = in / 1e6 * c.inputPricePerMillionUsd() + out / 1e6 * c.outputPricePerMillionUsd();
                results.saveUsage(request.attemptId(), "claude", in + out, cost);
            }
        });
    }
}
