package com.prova.evaluation;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicRetryableException;
import com.anthropic.errors.GatewayTimeoutException;
import com.anthropic.errors.InternalServerException;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.RequestTimeoutException;
import com.anthropic.errors.ServiceUnavailableException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;

/**
 * Calls Claude with structured output. Server-side refusal fallbacks are enabled: if the model declines,
 * the API retries on a fallback model instead of returning nothing.
 */
public class AnthropicClaudeGateway implements ClaudeGateway {

    private final AnthropicClient client;
    private final String model;
    private final long maxTokens;
    private final boolean fallbacks;
    private final BetaOutputConfig.Effort effort;

    public AnthropicClaudeGateway(AnthropicClient client, String model, long maxTokens, boolean fallbacks,
            String effort) {
        this.client = client;
        this.model = model;
        this.maxTokens = maxTokens;
        this.fallbacks = fallbacks;
        this.effort = BetaOutputConfig.Effort.of(effort);
    }

    /** Network trouble, timeouts, rate limits and server-side errors may pass; a bad key or request will not. */
    public static boolean isTransient(AnthropicException e) {
        return e instanceof AnthropicIoException || e instanceof AnthropicRetryableException
                || e instanceof RateLimitException || e instanceof InternalServerException
                || e instanceof OverloadedException || e instanceof ServiceUnavailableException
                || e instanceof GatewayTimeoutException || e instanceof RequestTimeoutException;
    }

    @Override
    public Reply evaluate(String system, String user) {
        MessageCreateParams.Builder base = MessageCreateParams.builder()
                .model(model)
                .maxTokens(maxTokens)
                .system(system);
        if (fallbacks) {
            base.fallbacksDefault().addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01);
        }
        StructuredMessageCreateParams<ClaudeEvaluation> params = base
                .outputConfig(ClaudeEvaluation.class, effort)
                .addUserMessage(user)
                .build();
        StructuredMessage<ClaudeEvaluation> message;
        try {
            message = client.beta().messages().create(params);
        } catch (AnthropicInvalidDataException e) {
            throw new InvalidReplyException("Reply did not match the schema", e);
        } catch (AnthropicException e) {
            if (isTransient(e)) {
                throw new UnavailableException("Claude is unavailable: " + e.getClass().getSimpleName(), e);
            }
            throw e;
        }
        long in = message.usage().inputTokens();
        long out = message.usage().outputTokens();
        BetaStopReason stop = message.stopReason().orElse(null);
        if (BetaStopReason.REFUSAL.equals(stop) || BetaStopReason.MAX_TOKENS.equals(stop)) {
            return new Reply(null, in, out);
        }
        try {
            ClaudeEvaluation evaluation = message.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(text -> text.text())
                    .findFirst()
                    .orElse(null);
            return new Reply(evaluation, in, out);
        } catch (AnthropicInvalidDataException e) {
            throw new InvalidReplyException("Reply did not match the schema", e);
        }
    }
}
