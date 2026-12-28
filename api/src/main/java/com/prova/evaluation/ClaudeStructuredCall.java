package com.prova.evaluation;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import java.util.Optional;

/** One schema-bound request to Claude, shared by the question generators. Nothing sent or received is logged. */
public record ClaudeStructuredCall(AnthropicClient client, String model, long maxTokens, boolean fallbacks,
        String effort) {

    /** {@code value} is empty when the model refused, stopped early or missed the schema. */
    public record Reply<T>(Optional<T> value, long inputTokens, long outputTokens) {
    }

    /** @throws ClaudeGateway.UnavailableException on a transient failure; configuration errors propagate */
    public <T> Reply<T> send(Class<T> schema, String system, String user) {
        MessageCreateParams.Builder base = MessageCreateParams.builder().model(model).maxTokens(maxTokens)
                .system(system);
        if (fallbacks) {
            base.fallbacksDefault().addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01);
        }
        StructuredMessage<T> message;
        try {
            message = client.beta().messages().create(base.outputConfig(schema, BetaOutputConfig.Effort.of(effort))
                    .addUserMessage(user).build());
        } catch (AnthropicInvalidDataException e) {
            return new Reply<>(Optional.empty(), 0, 0);
        } catch (AnthropicException e) {
            if (AnthropicClaudeGateway.isTransient(e)) {
                throw new ClaudeGateway.UnavailableException("Claude is unavailable: " + e.getClass().getSimpleName(),
                        e);
            }
            throw e;
        }
        long in = message.usage().inputTokens();
        long out = message.usage().outputTokens();
        BetaStopReason stop = message.stopReason().orElse(null);
        if (BetaStopReason.REFUSAL.equals(stop) || BetaStopReason.MAX_TOKENS.equals(stop)) {
            return new Reply<>(Optional.empty(), in, out);
        }
        try {
            return new Reply<>(message.content().stream().flatMap(block -> block.text().stream())
                    .map(text -> text.text()).findFirst(), in, out);
        } catch (AnthropicInvalidDataException e) {
            return new Reply<>(Optional.empty(), in, out);
        }
    }
}
