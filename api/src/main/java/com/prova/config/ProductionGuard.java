package com.prova.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * With the {@code prod} profile the application refuses to start on a development setup. Every external
 * service defaults to a mock for local work; a mock Apple verifier accepts {@code mock:<id>} as a login and the
 * log mail sender writes sign-in codes to the log, so a forgotten variable in production would be an account
 * takeover, not just a missing feature.
 */
@Component
@Profile("prod")
public class ProductionGuard {

    public ProductionGuard(Environment environment) {
        List<String> problems = problems(environment::getProperty);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Refusing to start with the prod profile:\n - "
                    + String.join("\n - ", problems));
        }
    }

    static List<String> problems(UnaryOperator<String> property) {
        List<String> problems = new ArrayList<>();
        requireNot(property, "prova.security.apple-verifier", "mock", "PROVA_APPLE_VERIFIER=apple", problems);
        requireNot(property, "prova.security.apple-revoker", "mock", "PROVA_APPLE_REVOKER=apple", problems);
        requireNot(property, "prova.security.mail-sender", "log",
                "a real e-mail sender (PROVA_MAIL_SENDER); none is implemented yet, the log sender prints codes",
                problems);
        requireNot(property, "prova.stt.provider", "mock", "PROVA_STT_PROVIDER=azure", problems);
        requireNot(property, "prova.evaluator.provider", "mock", "PROVA_EVALUATOR_PROVIDER=claude", problems);
        requireNot(property, "prova.subscription.provider", "mock", "PROVA_SUBSCRIPTION_PROVIDER=revenuecat",
                problems);
        String secret = property.apply("prova.security.jwt-secret");
        if (secret == null || secret.isBlank()) {
            problems.add("PROVA_JWT_SECRET is empty: tokens would be signed with a key that changes on restart");
        }
        String origins = property.apply("prova.web.allowed-origins");
        if (origins != null && origins.contains("http://")) {
            problems.add("PROVA_WEB_ORIGINS lists an http:// origin; the web app must be served over https");
        }
        return problems;
    }

    private static void requireNot(UnaryOperator<String> property, String key, String forbidden, String instead,
            List<String> problems) {
        String value = property.apply(key);
        if (value == null || value.isBlank() || forbidden.equals(value)) {
            problems.add(key + " is '" + (value == null ? "" : value) + "'; use " + instead);
        }
    }
}
