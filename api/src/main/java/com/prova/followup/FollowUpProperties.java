package com.prova.followup;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "prova.follow-up")
public record FollowUpProperties(
        /** Follow-ups in a row after one main question. */
        @DefaultValue("2") int maxDepth,
        /** Below this mean recognition confidence the user is asked to repeat instead of being misquoted. */
        @DefaultValue("0.5") double minConfidence,
        /** Low keeps the pause before the interviewer speaks short. */
        @DefaultValue("low") String effort,
        @DefaultValue("4000") long maxTokens,
        @DefaultValue("20s") Duration timeout) {
}
