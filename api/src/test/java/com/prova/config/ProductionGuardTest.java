package com.prova.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ProductionGuardTest {

    static Map<String, String> real() {
        Map<String, String> p = new HashMap<>();
        p.put("prova.security.apple-verifier", "apple");
        p.put("prova.security.apple-revoker", "apple");
        p.put("prova.security.mail-sender", "smtp");
        p.put("prova.stt.provider", "azure");
        p.put("prova.evaluator.provider", "claude");
        p.put("prova.subscription.provider", "revenuecat");
        p.put("prova.security.jwt-secret", "x".repeat(40));
        return p;
    }

    @Test
    void shouldAcceptAFullyConfiguredProductionSetup() {
        assertThat(ProductionGuard.problems(real()::get)).isEmpty();
    }

    @Test
    void shouldRejectTheDevelopmentDefaults() {
        Map<String, String> dev = new HashMap<>();
        dev.put("prova.security.apple-verifier", "mock");
        dev.put("prova.security.apple-revoker", "mock");
        dev.put("prova.security.mail-sender", "log");
        dev.put("prova.stt.provider", "mock");
        dev.put("prova.evaluator.provider", "mock");
        dev.put("prova.subscription.provider", "mock");
        dev.put("prova.security.jwt-secret", "");

        List<String> problems = ProductionGuard.problems(dev::get);

        assertThat(problems).hasSize(7);
        assertThat(problems).anyMatch(p -> p.contains("apple-verifier"));
        assertThat(problems).anyMatch(p -> p.contains("PROVA_JWT_SECRET"));
    }

    @Test
    void shouldRejectAnUnencryptedWebOrigin() {
        Map<String, String> p = real();
        p.put("prova.web.allowed-origins", "https://app.example.com,http://localhost:8081");

        assertThat(ProductionGuard.problems(p::get)).singleElement().asString().contains("PROVA_WEB_ORIGINS");
    }

    @Test
    void shouldRejectMissingSettings() {
        Map<String, String> p = real();
        p.remove("prova.security.apple-verifier");
        p.put("prova.security.jwt-secret", "  ");

        assertThat(ProductionGuard.problems(p::get)).hasSize(2);
    }
}
