package com.prova.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import com.prova.common.ApiException;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AppleRestAccountRevokerTest {

    static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");

    HttpServer server;
    KeyPair keys;
    final List<Map<String, String>> tokenCalls = new ArrayList<>();
    final List<Map<String, String>> revokeCalls = new ArrayList<>();
    int tokenStatus = 200;
    String tokenBody = "{\"access_token\":\"acc\",\"refresh_token\":\"ref\",\"id_token\":\"id-of:apple-1\"}";
    int revokeStatus = 200;

    @BeforeEach
    void start() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        keys = generator.generateKeyPair();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/auth/token", ex -> {
            tokenCalls.add(form(ex.getRequestBody().readAllBytes()));
            reply(ex, tokenStatus, tokenBody);
        });
        server.createContext("/auth/revoke", ex -> {
            revokeCalls.add(form(ex.getRequestBody().readAllBytes()));
            reply(ex, revokeStatus, "");
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    AppleRestAccountRevoker revoker() {
        String pem = "-----BEGIN PRIVATE KEY-----\\n"
                + Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded()) + "\\n-----END PRIVATE KEY-----";
        AppleTokenVerifier verifier = token -> {
            if (!token.startsWith("id-of:")) {
                throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "INVALID_APPLE_TOKEN", "x");
            }
            return new AppleTokenVerifier.AppleIdentity(token.substring(6), null);
        };
        return new AppleRestAccountRevoker("http://127.0.0.1:" + server.getAddress().getPort() + "/", "com.prova.app",
                "TEAM123456", "KEY1234567", pem, verifier, HttpClient.newHttpClient(), JsonMapper.builder().build(),
                Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofSeconds(5));
    }

    @Nested
    class Success {

        @Test
        void shouldExchangeTheCodeThenRevokeTheRefreshToken() {
            revoker().revoke("code-1", "apple-1");

            assertThat(tokenCalls).singleElement().satisfies(f -> {
                assertThat(f).containsEntry("client_id", "com.prova.app").containsEntry("code", "code-1")
                        .containsEntry("grant_type", "authorization_code").containsKey("client_secret");
                assertThat(f).doesNotContainKey("redirect_uri");
            });
            assertThat(revokeCalls).singleElement().satisfies(f -> assertThat(f)
                    .containsEntry("client_id", "com.prova.app").containsEntry("token", "ref")
                    .containsEntry("token_type_hint", "refresh_token").containsKey("client_secret"));
        }

        @Test
        void shouldRevokeTheAccessTokenWhenAppleSendsNoRefreshToken() {
            tokenBody = "{\"access_token\":\"acc\",\"id_token\":\"id-of:apple-1\"}";

            revoker().revoke("code-1", "apple-1");

            assertThat(revokeCalls).singleElement().satisfies(f -> assertThat(f).containsEntry("token", "acc")
                    .containsEntry("token_type_hint", "access_token"));
        }

        @Test
        void shouldSignAShortLivedClientSecretWithTheTeamKey() throws Exception {
            revoker().revoke("code-1", "apple-1");

            SignedJWT jwt = SignedJWT.parse(tokenCalls.get(0).get("client_secret"));
            assertThat(jwt.verify(new ECDSAVerifier((ECPublicKey) keys.getPublic()))).isTrue();
            assertThat(jwt.getHeader().getAlgorithm().getName()).isEqualTo("ES256");
            assertThat(jwt.getHeader().getKeyID()).isEqualTo("KEY1234567");
            var claims = jwt.getJWTClaimsSet();
            assertThat(claims.getIssuer()).isEqualTo("TEAM123456");
            assertThat(claims.getSubject()).isEqualTo("com.prova.app");
            assertThat(claims.getAudience()).containsExactly("https://appleid.apple.com");
            assertThat(claims.getIssueTime().toInstant()).isEqualTo(NOW);
            assertThat(claims.getExpirationTime().toInstant()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        }
    }

    @Nested
    class Failure {

        @Test
        void shouldRefuseACodeOfAnotherAppleIdWithoutRevokingAnything() {
            assertThatThrownBy(() -> revoker().revoke("code-1", "apple-2")).isInstanceOf(ApiException.class)
                    .hasFieldOrPropertyWithValue("code", "APPLE_ACCOUNT_MISMATCH");
            assertThat(revokeCalls).isEmpty();
        }

        @Test
        void shouldReportAnExpiredOrUsedCodeAsBadRequest() {
            tokenStatus = 400;
            tokenBody = "{\"error\":\"invalid_grant\"}";

            assertThatThrownBy(() -> revoker().revoke("old", "apple-1"))
                    .hasFieldOrPropertyWithValue("code", "APPLE_CODE_INVALID");
        }

        @Test
        void shouldReportConfigurationErrorsAndFailedRevocationAsUnavailable() {
            tokenStatus = 400;
            tokenBody = "{\"error\":\"invalid_client\"}";
            assertThatThrownBy(() -> revoker().revoke("c", "apple-1"))
                    .hasFieldOrPropertyWithValue("code", "APPLE_UNAVAILABLE");

            tokenStatus = 200;
            tokenBody = "{\"access_token\":\"acc\",\"refresh_token\":\"ref\",\"id_token\":\"id-of:apple-1\"}";
            revokeStatus = 500;
            assertThatThrownBy(() -> revoker().revoke("c", "apple-1"))
                    .hasFieldOrPropertyWithValue("code", "APPLE_UNAVAILABLE");
        }

        @Test
        void shouldReportAnUnverifiableIdTokenAsUnavailable() {
            tokenBody = "{\"access_token\":\"acc\",\"refresh_token\":\"ref\",\"id_token\":\"forged\"}";

            assertThatThrownBy(() -> revoker().revoke("c", "apple-1"))
                    .hasFieldOrPropertyWithValue("code", "APPLE_UNAVAILABLE");
            assertThat(revokeCalls).isEmpty();
        }

        @Test
        void shouldRefuseToStartWithAMissingOrInvalidKey() {
            assertThatThrownBy(() -> AppleRestAccountRevoker.parseKey("not a key"))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("PROVA_APPLE_PRIVATE_KEY");
        }
    }

    private static Map<String, String> form(byte[] body) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String pair : new String(body, StandardCharsets.UTF_8).split("&")) {
            String[] kv = pair.split("=", 2);
            out.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                    kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return out;
    }

    private static void reply(com.sun.net.httpserver.HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}
