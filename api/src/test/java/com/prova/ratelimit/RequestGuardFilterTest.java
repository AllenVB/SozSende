package com.prova.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.prova.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class RequestGuardFilterTest {

    final UserRepository users = mock(UserRepository.class);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    RequestGuardFilter filter(int userLimit, int ipLimit, int authIpLimit) {
        return new RequestGuardFilter(new FixedWindowLimiter(Clock.systemUTC()),
                new RateLimitProperties(true, userLimit, ipLimit, authIpLimit), users);
    }

    MockHttpServletResponse call(RequestGuardFilter filter, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setRemoteAddr("203.0.113.7");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    void signIn(UUID userId) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(userId.toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    void shouldReturn429WithRetryAfterWhenIpExceedsLimit() throws Exception {
        RequestGuardFilter filter = filter(100, 2, 2);
        call(filter, "/v1/health");
        call(filter, "/v1/health");

        MockHttpServletResponse third = call(filter, "/v1/health");

        assertThat(third.getStatus()).isEqualTo(429);
        assertThat(third.getHeader("Retry-After")).isNotBlank();
        assertThat(third.getContentAsString()).contains("RATE_LIMITED");
    }

    @Test
    void shouldLimitSignInEndpointsSeparately() throws Exception {
        RequestGuardFilter filter = filter(100, 100, 1);
        call(filter, "/v1/auth/guest");

        assertThat(call(filter, "/v1/auth/guest").getStatus()).isEqualTo(429);
        assertThat(call(filter, "/v1/health").getStatus()).isEqualTo(200);
    }

    @Test
    void shouldLimitEachUser() throws Exception {
        UUID userId = UUID.randomUUID();
        when(users.existsById(userId)).thenReturn(true);
        signIn(userId);
        RequestGuardFilter filter = filter(1, 100, 100);
        call(filter, "/v1/me");

        assertThat(call(filter, "/v1/me").getStatus()).isEqualTo(429);
    }

    @Test
    void shouldRejectTokenOfDeletedAccount() throws Exception {
        UUID userId = UUID.randomUUID();
        when(users.existsById(userId)).thenReturn(false);
        signIn(userId);

        MockHttpServletResponse response = call(filter(100, 100, 100), "/v1/me");

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("ACCOUNT_DELETED");
    }
}
