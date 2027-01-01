package com.prova.jobposting;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Limits for questions generated from a job posting or a CV; the pasted text itself is never stored. */
@ConfigurationProperties(prefix = "prova.job-posting")
public record JobPostingProperties(
        @DefaultValue("200") int minChars,
        @DefaultValue("8000") int maxChars,
        @DefaultValue("5") int questionsPerPosting,
        /** Pasted texts of each kind per rolling 24 hours and user; each one costs a Claude call. */
        @DefaultValue("3") int postingsPerDay) {
}
