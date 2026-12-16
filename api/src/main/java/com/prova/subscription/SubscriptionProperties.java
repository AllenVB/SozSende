package com.prova.subscription;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Apple in-app subscriptions through RevenueCat (SPEC 8, phase 5). {@code freeDailyAnalyses} is the free
 * plan's daily limit; subscribers get {@code prova.attempts.daily-analysis-limit}.
 */
@ConfigurationProperties(prefix = "prova.subscription")
public record SubscriptionProperties(
        @DefaultValue("mock") String provider,
        @DefaultValue("premium") String entitlement,
        @DefaultValue("8") int freeDailyAnalyses,
        /** Exact Authorization header value RevenueCat sends with webhooks; blank disables the webhook. */
        String webhookAuthorization,
        @DefaultValue RevenueCat revenueCat) {

    public record RevenueCat(String secretApiKey,
            @DefaultValue("https://api.revenuecat.com/v1") URI baseUrl,
            @DefaultValue("10s") Duration timeout) {
    }
}
