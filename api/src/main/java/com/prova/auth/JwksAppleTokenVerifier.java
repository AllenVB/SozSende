package com.prova.auth;

import com.prova.common.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/** Checks signature (Apple's public keys), issuer, audience (our bundle id) and expiry. */
public class JwksAppleTokenVerifier implements AppleTokenVerifier {

    static final String ISSUER = "https://appleid.apple.com";
    static final String JWKS = "https://appleid.apple.com/auth/keys";

    private final NimbusJwtDecoder decoder;

    public JwksAppleTokenVerifier(String audience) {
        if (audience == null || audience.isBlank()) {
            throw new IllegalStateException("PROVA_APPLE_AUDIENCE (bundle id) is required for Apple sign-in");
        }
        decoder = NimbusJwtDecoder.withJwkSetUri(JWKS).jwsAlgorithm(SignatureAlgorithm.RS256).build();
        OAuth2TokenValidator<Jwt> audienceCheck = new JwtClaimValidator<List<String>>("aud",
                aud -> aud != null && aud.contains(audience));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(ISSUER),
                audienceCheck));
    }

    @Override
    public AppleIdentity verify(String identityToken) {
        try {
            Jwt jwt = decoder.decode(identityToken);
            return new AppleIdentity(jwt.getSubject(), jwt.getClaimAsString("email"));
        } catch (JwtException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_APPLE_TOKEN", "Apple token is invalid");
        }
    }
}
