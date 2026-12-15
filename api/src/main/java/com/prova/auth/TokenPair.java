package com.prova.auth;

import java.util.UUID;

public record TokenPair(String accessToken, long expiresInSeconds, String refreshToken, UUID userId, boolean guest) {
}
