package com.prova.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Requests per minute (SPEC 10). Sign-in endpoints get a lower per-IP budget against code guessing. */
@ConfigurationProperties(prefix = "prova.rate-limit")
public record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("120") int userPerMinute,
        @DefaultValue("300") int ipPerMinute,
        @DefaultValue("30") int authIpPerMinute) {
}
