package com.prova.subscription;

import java.util.UUID;

/** The source of truth for purchases; the app's own claims are never trusted (SPEC 8). */
public interface EntitlementSource {

    StoreEntitlement fetch(UUID userId);
}
