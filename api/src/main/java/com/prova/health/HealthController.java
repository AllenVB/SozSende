package com.prova.health;

import com.prova.config.AppProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/health")
@RequiredArgsConstructor
@Tag(name = "health")
public class HealthController {

    private final AppProperties appProperties;
    private final JdbcClient jdbcClient;

    @GetMapping
    @Operation(summary = "Service and database status, used by the mobile app on start")
    public HealthResponse health() {
        String database;
        try {
            jdbcClient.sql("select 1").query(Integer.class).single();
            database = "UP";
        } catch (RuntimeException e) {
            database = "DOWN";
        }
        String status = "UP".equals(database) ? "UP" : "DEGRADED";
        return new HealthResponse(status, appProperties.appName(), appProperties.version(), database);
    }

    public record HealthResponse(String status, String appName, String version, String database) {
    }
}
