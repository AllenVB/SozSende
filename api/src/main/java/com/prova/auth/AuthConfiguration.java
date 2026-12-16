package com.prova.auth;

import java.net.http.HttpClient;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class AuthConfiguration {

    @Bean
    AppleTokenVerifier appleTokenVerifier(SecurityProperties properties) {
        return switch (properties.appleVerifier()) {
            case "mock" -> new MockAppleTokenVerifier();
            case "apple" -> new JwksAppleTokenVerifier(properties.appleAudience());
            default -> throw new IllegalStateException("Unknown PROVA_APPLE_VERIFIER: " + properties.appleVerifier());
        };
    }

    @Bean
    AppleAccountRevoker appleAccountRevoker(SecurityProperties properties, AppleTokenVerifier verifier,
            JsonMapper json, Clock clock) {
        return switch (properties.appleRevoker()) {
            case "mock" -> new MockAppleAccountRevoker();
            case "apple" -> new AppleRestAccountRevoker(properties.appleBaseUrl(), properties.appleAudience(),
                    properties.appleTeamId(), properties.appleKeyId(), properties.applePrivateKey(), verifier,
                    HttpClient.newBuilder().connectTimeout(properties.appleTimeout()).build(), json, clock,
                    properties.appleTimeout());
            default -> throw new IllegalStateException("Unknown PROVA_APPLE_REVOKER: " + properties.appleRevoker());
        };
    }

    @Bean
    MailSender mailSender(SecurityProperties properties) {
        return switch (properties.mailSender()) {
            case "log" -> new LogMailSender();
            default -> throw new IllegalStateException("Unknown PROVA_MAIL_SENDER: " + properties.mailSender());
        };
    }
}
