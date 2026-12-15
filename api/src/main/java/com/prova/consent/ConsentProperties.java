package com.prova.consent;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Current text version per consent type; granting an older version does not count. */
@ConfigurationProperties(prefix = "prova.consent")
public record ConsentProperties(Map<ConsentType, String> versions) {

    public String currentVersion(ConsentType type) {
        String v = versions == null ? null : versions.get(type);
        if (v == null) {
            throw new IllegalStateException("No consent version configured for " + type);
        }
        return v;
    }
}
