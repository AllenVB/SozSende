package com.prova.subscription;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Default for local runs and tests: nobody is subscribed until {@link #grant} is called. */
public class MockEntitlementSource implements EntitlementSource {

    private final Map<UUID, StoreEntitlement> entitlements = new ConcurrentHashMap<>();

    @Override
    public StoreEntitlement fetch(UUID userId) {
        return entitlements.getOrDefault(userId, StoreEntitlement.none());
    }

    public void grant(UUID userId, String productId, Instant expiresAt) {
        entitlements.put(userId, new StoreEntitlement(true, productId, expiresAt));
    }

    public void expire(UUID userId, Instant expiredAt) {
        StoreEntitlement current = fetch(userId);
        entitlements.put(userId, new StoreEntitlement(false, current.productId(), expiredAt));
    }
}
