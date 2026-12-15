package com.prova.auth;

import com.prova.common.ApiException;
import com.prova.user.User;
import com.prova.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Short-lived access JWT + rotating opaque refresh token (SPEC 10). */
@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final SecurityProperties properties;
    private final Clock clock;

    @Transactional
    public TokenPair issue(User user) {
        return issue(user, UUID.randomUUID());
    }

    /**
     * Rotates a refresh token. Presenting an already-used token means it leaked: the whole family is
     * revoked and the caller must sign in again.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public TokenPair refresh(String presented) {
        Instant now = clock.instant();
        RefreshToken token = refreshTokens.findByTokenHash(Hashing.sha256(presented))
                .orElseThrow(TokenService::invalid);
        if (token.getRevokedAt() != null) {
            refreshTokens.revokeFamily(token.getFamilyId(), now);
            throw invalid();
        }
        if (!token.isUsable(now)) {
            throw invalid();
        }
        User user = users.findById(token.getUserId()).filter(u -> !u.isDeleted()).orElseThrow(TokenService::invalid);
        token.revoke(now);
        return issue(user, token.getFamilyId());
    }

    @Transactional
    public void revokeAll(UUID userId) {
        refreshTokens.revokeAllForUser(userId, clock.instant());
    }

    private TokenPair issue(User user, UUID familyId) {
        Instant now = clock.instant();
        Instant accessExpiry = now.plus(properties.accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(accessExpiry)
                .claim("guest", user.isGuest())
                .build();
        String access = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        String refresh = Hashing.randomToken();
        refreshTokens.save(RefreshToken.issue(user.getId(), familyId, Hashing.sha256(refresh), now,
                now.plus(properties.refreshTokenTtl())));
        return new TokenPair(access, properties.accessTokenTtl().toSeconds(), refresh, user.getId(), user.isGuest());
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Refresh token is invalid");
    }
}
