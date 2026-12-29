package com.prova.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Browser origins that may call the API (the web app). Empty means none: phones do not need CORS. Only exact
 * origins are accepted, because any listed page can use the API with a token it holds.
 */
@ConfigurationProperties(prefix = "prova.web")
public record WebProperties(@DefaultValue List<String> allowedOrigins) {

    public WebProperties {
        allowedOrigins = allowedOrigins.stream().map(String::strip).filter(o -> !o.isEmpty()).toList();
        for (String origin : allowedOrigins) {
            if (!origin.matches("https?://[^/*\\s]+")) {
                throw new IllegalArgumentException(
                        "PROVA_WEB_ORIGINS must list exact origins such as https://app.example.com, got: " + origin);
            }
        }
    }
}
