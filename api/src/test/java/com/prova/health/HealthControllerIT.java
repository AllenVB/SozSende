package com.prova.health;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@IntegrationTest
class HealthControllerIT {

    @Autowired
    MockMvcTester mvc;

    @Test
    void shouldReportUpWithoutAuthenticationWhenDatabaseIsReachable() {
        var result = mvc.get().uri("/v1/health").exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("UP");
        assertThat(result).bodyJson().extractingPath("$.database").isEqualTo("UP");
        assertThat(result).bodyJson().extractingPath("$.appName").isEqualTo("prova");
    }

    @Test
    void shouldReturnProblemDetailsWhenProtectedEndpointIsCalledWithoutToken() {
        var result = mvc.get().uri("/v1/me").exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHORIZED");
    }
}
