package com.prova.evaluation;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EvaluationConfiguration {

    @ConfigurationProperties(prefix = "prova.evaluator")
    public record EvaluatorProperties(@DefaultValue("mock") String provider, Claude claude) {

        public record Claude(String apiKey, @DefaultValue("claude-opus-5-5") String model,
                @DefaultValue("4000") long maxTokens, @DefaultValue("true") boolean fallbacks) {
        }
    }

    @Bean
    AnswerEvaluator answerEvaluator(EvaluatorProperties properties) {
        return switch (properties.provider()) {
            case "mock" -> new MockAnswerEvaluator();
            default -> throw new IllegalStateException("Unknown PROVA_EVALUATOR_PROVIDER: " + properties.provider());
        };
    }
}
