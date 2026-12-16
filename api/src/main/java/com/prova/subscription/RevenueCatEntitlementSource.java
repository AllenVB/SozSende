package com.prova.subscription;

import com.prova.common.ApiException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the customer from RevenueCat's REST API with the secret key (never shipped in the app). */
@Slf4j
public class RevenueCatEntitlementSource implements EntitlementSource {

    private final HttpClient http;
    private final SubscriptionProperties properties;
    private final JsonMapper json;
    private final Clock clock;

    public RevenueCatEntitlementSource(HttpClient http, SubscriptionProperties properties, JsonMapper json,
            Clock clock) {
        this.http = http;
        this.properties = properties;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public StoreEntitlement fetch(UUID userId) {
        SubscriptionProperties.RevenueCat rc = properties.revenueCat();
        URI uri = URI.create(rc.baseUrl().toString().replaceAll("/+$", "") + "/subscribers/" + userId);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(rc.timeout())
                .header("Authorization", "Bearer " + rc.secretApiKey())
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                log.warn("RevenueCat subscriber lookup failed with HTTP {}", response.statusCode());
                throw unavailable();
            }
            return parse(json.readTree(response.body()), properties.entitlement(), clock.instant());
        } catch (IOException e) {
            log.warn("RevenueCat subscriber lookup failed: {}", e.getClass().getSimpleName());
            throw unavailable();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        }
    }

    /** Active when the entitlement has no end, or its end or grace period is still ahead. */
    static StoreEntitlement parse(JsonNode root, String entitlementId, Instant now) {
        JsonNode e = root.path("subscriber").path("entitlements").path(entitlementId);
        if (e.isMissingNode() || e.isNull()) {
            return StoreEntitlement.none();
        }
        Instant expires = instant(e.path("expires_date"));
        Instant grace = instant(e.path("grace_period_expires_date"));
        String product = e.path("product_identifier").isString() ? e.path("product_identifier").asString() : null;
        boolean active = expires == null || expires.isAfter(now) || (grace != null && grace.isAfter(now));
        Instant end = grace != null && (expires == null || grace.isAfter(expires)) ? grace : expires;
        return new StoreEntitlement(active, product, end);
    }

    private static Instant instant(JsonNode node) {
        return node.isString() ? Instant.parse(node.asString()) : null;
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STORE_UNAVAILABLE",
                "Subscription status could not be checked; try again later");
    }
}
