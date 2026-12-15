package com.prova.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Product-level settings. The brand name is read only from here (SPEC: single config value). */
@ConfigurationProperties(prefix = "prova")
public record AppProperties(String appName, String version) {
}
