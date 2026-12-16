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
        @DefaultValue("5") int emailCodesPerHour) {
}
