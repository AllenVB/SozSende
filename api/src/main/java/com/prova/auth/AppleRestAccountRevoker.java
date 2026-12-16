package com.prova.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.prova.common.ApiException;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sign in with Apple REST API: {@code POST /auth/token} (authorization_code) then {@code POST /auth/revoke}.
 * The client secret is an ES256 JWT signed with the team's Sign in with Apple key, made per call and never stored.
 * Logs Apple's error code only, never tokens.
 */
@Slf4j
public class AppleRestAccountRevoker implements AppleAccountRevoker {

    static final String AUDIENCE = "https://appleid.apple.com";
    static final Duration SECRET_TTL = Duration.ofMinutes(5);

    private final String baseUrl;
    private final String clientId;
    private final String teamId;
    private final String keyId;
    private final ECPrivateKey privateKey;
    private final AppleTokenVerifier verifier;
    private final HttpClient http;
    private final JsonMapper json;
    private final Clock clock;
    private final Duration timeout;

    public AppleRestAccountRevoker(String baseUrl, String clientId, String teamId, String keyId, String privateKeyPem,
            AppleTokenVerifier verifier, HttpClient http, JsonMapper json, Clock clock, Duration timeout) {
        this.baseUrl = require(baseUrl, "PROVA_APPLE_BASE_URL").replaceAll("/$", "");
        this.clientId = require(clientId, "PROVA_APPLE_AUDIENCE");
        this.teamId = require(teamId, "PROVA_APPLE_TEAM_ID");
        this.keyId = require(keyId, "PROVA_APPLE_KEY_ID");
        this.privateKey = parseKey(require(privateKeyPem, "PROVA_APPLE_PRIVATE_KEY"));
        this.verifier = verifier;
        this.http = http;
        this.json = json;
        this.clock = clock;
        this.timeout = timeout;
    }

    @Override
    public void revoke(String authorizationCode, String appleSubject) {
        String secret = clientSecret();
        Map<String, String> exchange = new LinkedHashMap<>();
        exchange.put("client_id", clientId);
        exchange.put("client_secret", secret);
        exchange.put("code", authorizationCode);
        exchange.put("grant_type", "authorization_code");
        HttpResponse<String> tokenReply = post("/auth/token", exchange);
        if (tokenReply.statusCode() == 400 && "invalid_grant".equals(errorCode(tokenReply.body()))) {
            throw ApiException.badRequest("APPLE_CODE_INVALID", "Apple authorization code is invalid or expired");
        }
        if (tokenReply.statusCode() != 200) {
            log.warn("Apple token exchange failed: HTTP {} {}", tokenReply.statusCode(), errorCode(tokenReply.body()));
            throw unavailable();
        }
        JsonNode tokens = json.readTree(tokenReply.body());
        String subject;
        try {
            subject = verifier.verify(text(tokens, "id_token")).subject();
        } catch (ApiException e) {
            log.warn("Apple id_token from the token exchange did not verify");
            throw unavailable();
        }
        if (!subject.equals(appleSubject)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "APPLE_ACCOUNT_MISMATCH",
                    "The Apple ID does not belong to this account");
        }
        String refresh = text(tokens, "refresh_token");
        boolean useRefresh = refresh != null && !refresh.isBlank();
        Map<String, String> revoke = new LinkedHashMap<>();
        revoke.put("client_id", clientId);
        revoke.put("client_secret", secret);
        revoke.put("token", useRefresh ? refresh : text(tokens, "access_token"));
        revoke.put("token_type_hint", useRefresh ? "refresh_token" : "access_token");
        HttpResponse<String> revokeReply = post("/auth/revoke", revoke);
        if (revokeReply.statusCode() != 200) {
            log.warn("Apple token revocation failed: HTTP {} {}", revokeReply.statusCode(),
                    errorCode(revokeReply.body()));
            throw unavailable();
        }
    }

    /** ES256 JWT: header kid; claims iss (team), iat, exp, aud (Apple), sub (client id). */
    String clientSecret() {
        Instant now = clock.instant();
        JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer(teamId).issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(SECRET_TTL))).audience(AUDIENCE).subject(clientId).build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(keyId).build(), claims);
        try {
            jwt.sign(new ECDSASigner(privateKey));
        } catch (JOSEException e) {
            throw new IllegalStateException("Cannot sign the Apple client secret", e);
        }
        return jwt.serialize();
    }

    private HttpResponse<String> post(String path, Map<String, String> form) {
        String body = form.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(e.getValue() == null ? "" : e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(timeout)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            log.warn("Apple {} unreachable: {}", path, e.getClass().getSimpleName());
            throw unavailable();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        }
    }

    private String errorCode(String body) {
        try {
            return text(json.readTree(body), "error");
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node == null ? null : node.get(field);
        return v == null || v.isNull() ? null : v.asString();
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "APPLE_UNAVAILABLE",
                "Apple could not be reached; nothing was deleted, please try again");
    }

    /** PKCS#8 PEM as downloaded from Apple (.p8); "\n" escapes from a one-line env value are accepted. */
    static ECPrivateKey parseKey(String pem) {
        String base64 = pem.replace("\\n", "\n").replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        try {
            return (ECPrivateKey) KeyFactory.getInstance("EC")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
        } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
            throw new IllegalStateException("PROVA_APPLE_PRIVATE_KEY is not a PKCS#8 EC private key", e);
        }
    }

    private static String require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required for Apple token revocation");
        }
        return value;
    }
}
