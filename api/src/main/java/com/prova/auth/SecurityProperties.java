package com.prova.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "prova.security")
public record SecurityProperties(
        String jwtSecret,
        @DefaultValue("prova") String issuer,
        @DefaultValue("15m") Duration accessTokenTtl,
        @DefaultValue("30d") Duration refreshTokenTtl,
        @DefaultValue("10m") Duration emailCodeTtl,
        @DefaultValue("5") int emailCodeMaxAttempts,
        @DefaultValue("mock") String appleVerifier,
        String appleAudience,
        @DefaultValue("log") String mailSender,
        @DefaultValue("5") int emailCodesPerHour,
        /** mock | apple: revoke Sign in with Apple tokens on account deletion (App Store 5.1.1(v)). */
        @DefaultValue("mock") String appleRevoker,
        String appleTeamId,
        String appleKeyId,
        /** Contents of the Sign in with Apple .p8 key (PKCS#8 PEM); backslash-n escapes are accepted. */
        String applePrivateKey,
        @DefaultValue("https://appleid.apple.com") String appleBaseUrl,
        @DefaultValue("10s") Duration appleTimeout) {
}
