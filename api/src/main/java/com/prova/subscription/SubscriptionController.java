package com.prova.subscription;

import com.prova.auth.CurrentUser;
import com.prova.common.ApiException;
import com.prova.subscription.SubscriptionService.SubscriptionView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequiredArgsConstructor
@Tag(name = "subscription")
public class SubscriptionController {

    private final SubscriptionService subscriptions;
    private final SubscriptionProperties properties;

    @GetMapping("/v1/subscription")
    public SubscriptionView subscription() {
        return subscriptions.view(CurrentUser.id());
    }

    @PostMapping("/v1/subscription/sync")
    @Operation(description = "Re-reads the purchase state from the store after a purchase or restore in the app.")
    public SubscriptionView sync() {
        return subscriptions.sync(CurrentUser.id());
    }

    public record WebhookResult(int synced) {
    }

    @PostMapping("/v1/webhooks/revenuecat")
    @Operation(description = "RevenueCat webhook; authenticated by the shared Authorization header value.")
    public WebhookResult revenueCatWebhook(@RequestHeader(name = "Authorization", required = false) String auth,
            @RequestBody JsonNode body) {
        String expected = properties.webhookAuthorization();
        if (expected == null || expected.isBlank()) {
            throw ApiException.notFound("Webhook");
        }
        if (auth == null || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                auth.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Invalid webhook credentials");
        }
        return new WebhookResult(subscriptions.handleWebhook(body));
    }
}
