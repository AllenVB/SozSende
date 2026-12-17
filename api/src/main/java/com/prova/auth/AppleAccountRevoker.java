package com.prova.auth;

/**
 * Revokes the app's Sign in with Apple authorization when an account is deleted (App Store 5.1.1(v)).
 * The app sends a fresh authorization code obtained just before deletion; nothing from Apple is stored.
 */
public interface AppleAccountRevoker {

    /**
     * Exchanges {@code authorizationCode} for tokens, checks they belong to {@code appleSubject} and revokes them.
     *
     * @throws com.prova.common.ApiException 400 APPLE_CODE_INVALID (expired or used code), 403
     *         APPLE_ACCOUNT_MISMATCH (code of another Apple ID), 503 APPLE_UNAVAILABLE (Apple or configuration)
     */
    void revoke(String authorizationCode, String appleSubject);
}
