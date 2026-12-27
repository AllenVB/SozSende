package com.prova.stt;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "prova.stt")
public record SttProperties(
        @DefaultValue("mock") String provider,
        @DefaultValue("tr-TR") String locale,
        Azure azure) {

    public record Azure(String key, @DefaultValue("westeurope") String region, String endpoint,
            @DefaultValue("2024-11-15") String apiVersion, @DefaultValue("60s") Duration timeout,
            @DefaultValue("0.36") double pricePerHourUsd,
            /** Terms to favour in interview answers; needs apiVersion 2025-10-15. Empty sends none. */
            java.util.List<String> phrases) {

        public String baseUrl() {
            return endpoint != null && !endpoint.isBlank() ? endpoint.replaceAll("/$", "")
                    : "https://" + region + ".api.cognitive.microsoft.com";
        }
    }
}
