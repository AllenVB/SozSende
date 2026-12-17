package com.prova.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.core.JsonValue;
import com.anthropic.core.http.Headers;
import org.junit.jupiter.api.Test;

class AnthropicClaudeGatewayTest {

    @Test
    void shouldTreatNetworkAndOverloadErrorsAsTransient() {
        assertThat(AnthropicClaudeGateway.isTransient(new AnthropicIoException("reset"))).isTrue();
        assertThat(AnthropicClaudeGateway.isTransient(RateLimitException.builder().headers(Headers.builder().build())
                .body(JsonValue.from("error")).build())).isTrue();
    }

    @Test
    void shouldNotTreatBadKeyOrSchemaErrorsAsTransient() {
        assertThat(AnthropicClaudeGateway.isTransient(UnauthorizedException.builder()
                .headers(Headers.builder().build()).body(JsonValue.from("error")).build())).isFalse();
        assertThat(AnthropicClaudeGateway.isTransient(new AnthropicInvalidDataException("bad"))).isFalse();
    }
}
