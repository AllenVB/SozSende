package com.prova.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WebPropertiesTest {

    @Test
    void shouldKeepExactOriginsAndIgnoreBlanks() {
        var web = new WebProperties(List.of(" https://app.example.com", "", "http://localhost:8081"));

        assertThat(web.allowedOrigins()).containsExactly("https://app.example.com", "http://localhost:8081");
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "https://*.example.com", "https://app.example.com/", "app.example.com", "null"})
    void shouldRejectAnythingButAnExactOrigin(String origin) {
        assertThatIllegalArgumentException().isThrownBy(() -> new WebProperties(List.of(origin)));
    }
}
