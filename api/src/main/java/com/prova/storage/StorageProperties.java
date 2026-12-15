package com.prova.storage;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code endpoint} is used by the API itself; {@code publicEndpoint} is what the phone can reach and is
 * baked into presigned URLs (e.g. http://192.168.1.20:9000 for a device on the same Wi-Fi).
 */
@ConfigurationProperties(prefix = "prova.storage")
public record StorageProperties(
        String endpoint,
        String publicEndpoint,
        @DefaultValue("us-east-1") String region,
        String accessKey,
        String secretKey,
        @DefaultValue("prova-audio") String bucket,
        @DefaultValue("true") boolean pathStyle,
        @DefaultValue("10m") Duration uploadUrlTtl,
        @DefaultValue("10m") Duration downloadUrlTtl) {
}
