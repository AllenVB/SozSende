package com.prova.auth;

/** Verifies the identity token the app receives from Sign in with Apple. */
public interface AppleTokenVerifier {

    record AppleIdentity(String subject, String email) {
    }

    /** @throws com.prova.common.ApiException 401 INVALID_APPLE_TOKEN when the token is not valid */
    AppleIdentity verify(String identityToken);
}
