package com.prova.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
    MailSender mailSender(SecurityProperties properties) {
        return switch (properties.mailSender()) {
            case "log" -> new LogMailSender();
            default -> throw new IllegalStateException("Unknown PROVA_MAIL_SENDER: " + properties.mailSender());
        };
    }
}
