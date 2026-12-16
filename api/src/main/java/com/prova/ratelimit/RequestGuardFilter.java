package com.prova.ratelimit;

import com.prova.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs after the bearer token is checked: per-IP and per-user request limits, and rejects tokens of
 * accounts that were deleted in the meantime (access tokens live up to 15 minutes).
 */
public class RequestGuardFilter extends OncePerRequestFilter {

    private final FixedWindowLimiter limiter;
    private final RateLimitProperties properties;
    private final UserRepository users;

    public RequestGuardFilter(FixedWindowLimiter limiter, RateLimitProperties properties, UserRepository users) {
        this.limiter = limiter;
        this.properties = properties;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (properties.enabled() && path.startsWith("/v1/")) {
            boolean auth = path.startsWith("/v1/auth/");
            int ipLimit = auth ? properties.authIpPerMinute() : properties.ipPerMinute();
            String ipKey = (auth ? "auth-ip:" : "ip:") + request.getRemoteAddr();
            if (!limiter.tryAcquire(ipKey, ipLimit)) {
                reject(response, HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many requests");
                return;
            }
        }
        UUID userId = currentUser();
        if (userId != null) {
            if (properties.enabled() && !limiter.tryAcquire("user:" + userId, properties.userPerMinute())) {
                reject(response, HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many requests");
                return;
            }
            if (!users.existsById(userId)) {
                reject(response, HttpStatus.UNAUTHORIZED, "ACCOUNT_DELETED", "Account no longer exists");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static UUID currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            try {
                return UUID.fromString(jwt.getSubject());
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        return null;
    }

    private void reject(HttpServletResponse response, HttpStatus status, String code, String detail)
            throws IOException {
        response.setStatus(status.value());
        if (status == HttpStatus.TOO_MANY_REQUESTS) {
            response.setHeader("Retry-After", Long.toString(limiter.secondsToReset()));
        }
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + status.getReasonPhrase()
                + "\",\"status\":" + status.value() + ",\"detail\":\"" + detail + "\",\"code\":\"" + code + "\"}");
    }
}
