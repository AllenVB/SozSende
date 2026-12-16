package com.prova.subscription;

import java.net.http.HttpClient;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SubscriptionConfiguration {

    @Bean
    EntitlementSource entitlementSource(SubscriptionProperties properties, JsonMapper json, Clock clock) {
        return switch (properties.provider()) {
            case "mock" -> new MockEntitlementSource();
            case "revenuecat" -> {
                String key = properties.revenueCat().secretApiKey();
                if (key == null || key.isBlank()) {
                    throw new IllegalStateException("PROVA_SUBSCRIPTION_PROVIDER=revenuecat needs REVENUECAT_SECRET_API_KEY");
                }
                HttpClient http = HttpClient.newBuilder().connectTimeout(properties.revenueCat().timeout()).build();
                yield new RevenueCatEntitlementSource(http, properties, json, clock);
            }
            default -> throw new IllegalStateException("Unknown PROVA_SUBSCRIPTION_PROVIDER: " + properties.provider());
        };
    }
}
