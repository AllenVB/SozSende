package com.prova.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@IntegrationTest
@TestPropertySource(properties = "prova.web.allowed-origins=https://app.example.com")
class CorsIT {

    @Autowired
    MockMvcTester mvc;

    private MvcTestResult preflight(String origin) {
        return mvc.options().uri("/v1/me").header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization").exchange();
    }

    @Test
    void shouldAnswerThePreflightOfTheWebAppWithoutAToken() {
        var result = preflight("https://app.example.com");

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://app.example.com");
        assertThat(result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)).isNull();
    }

    @Test
    void shouldRefuseOtherOrigins() {
        assertThat(preflight("https://evil.example.com")).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldLetTheWebAppReadErrorAnswers() {
        var result = mvc.get().uri("/v1/me").header(HttpHeaders.ORIGIN, "https://app.example.com").exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result).hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://app.example.com");
    }
}
