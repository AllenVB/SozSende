package com.prova.auth;

import com.prova.common.ApiException;
import org.springframework.http.HttpStatus;

/** Local development only: accepts {@code mock:<subject>[:<email>]}. Never enabled in production. */
public class MockAppleTokenVerifier implements AppleTokenVerifier {

    @Override
    public AppleIdentity verify(String identityToken) {
        String[] parts = identityToken == null ? new String[0] : identityToken.split(":", 3);
        if (parts.length < 2 || !"mock".equals(parts[0]) || parts[1].isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_APPLE_TOKEN", "Apple token is invalid");
        }
        return new AppleIdentity(parts[1], parts.length == 3 ? parts[2] : null);
    }
}
