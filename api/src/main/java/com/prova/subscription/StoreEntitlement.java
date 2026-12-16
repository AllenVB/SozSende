package com.prova.subscription;

import java.time.Instant;

/** What the store says about the user's premium entitlement; {@code expiresAt} null means no end date. */
public record StoreEntitlement(boolean active, String productId, Instant expiresAt) {

    public static StoreEntitlement none() {
        return new StoreEntitlement(false, null, null);
    }
}
