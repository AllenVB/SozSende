package com.prova.jobposting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.prova.IntegrationTest;
import com.prova.consent.ConsentProperties;
import com.prova.consent.ConsentType;
import com.prova.evaluation.ClaudeGateway;
import com.prova.support.ApiClient;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class CvQuestionsIT {

    static final String CV = "Ayşe Yılmaz\nayse@ornek.com | 0532 111 22 33\nDoğum tarihi: 01.02.1995\n"
            + "2019-2021 Mağaza sorumlusu: 12 kişilik ekibi yönettim, aylık ciroyu yüzde yirmi artırdım.\n"
            + "2021-2024 Satış uzmanı: kurumsal müşterilerle görüştüm, teklif süreçlerini baştan kurdum ve raporladım.";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    ConsentProperties consents;

    @MockitoSpyBean
    JobQuestionGenerator generator;

    ApiClient api;
    String token;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
        token = api.guestToken();
    }

    void consent(ConsentType type) {
        assertThat(api.post(token, "/v1/consents", Map.of("type", type.name(), "textVersion",
                consents.currentVersion(type))).status()).isEqualTo(201);
    }

    ApiClient.Response send(String cv) {
        return api.post(token, "/v1/me/cv-questions", Map.of("cv", cv));
    }

    @Test
    void shouldNotAcceptTheJobPostingConsentForACv() {
        consent(ConsentType.JOB_POSTING);

        ApiClient.Response r = send(CV);

        assertThat(r.status()).isEqualTo(403);
        assertThat(r.body().path("code").asString()).isEqualTo("CONSENT_REQUIRED");
        verify(generator, never()).generate(any(), any());
    }

    @Test
    void shouldRemoveContactDetailsBeforeTheTextLeavesTheServer() {
        consent(ConsentType.CV);

        assertThat(send(CV).status()).isEqualTo(201);

        ArgumentCaptor<String> sent = ArgumentCaptor.forClass(String.class);
        verify(generator).generate(eq(QuestionSource.CV), sent.capture());
        assertThat(sent.getValue()).contains("2019-2021 Mağaza sorumlusu", "2021-2024 Satış uzmanı")
                .doesNotContain("ornek.com", "0532", "1995");
    }

    @Test
    void shouldKeepCvQuestionsApartFromPostingQuestionsAndOtherUsers() {
        consent(ConsentType.CV);

        JsonNode created = send(CV).body();

        assertThat(created).hasSize(5);
        assertThat(api.get(token, "/v1/me/cv-questions?latest=true").body()).hasSize(5);
        assertThat(api.get(token, "/v1/me/job-questions").body()).isEmpty();
        assertThat(api.get(api.guestToken(), "/v1/me/cv-questions").body()).isEmpty();
    }

    @Test
    void shouldExportTheQuestionsButNotTheCv() {
        consent(ConsentType.CV);
        send(CV);

        JsonNode export = api.get(token, "/v1/me/export").body();

        assertThat(export.get("ownQuestions")).hasSize(5);
        assertThat(export.get("ownQuestions").get(0).get("source").asString()).isEqualTo("CV");
        assertThat(export.toString()).doesNotContain("Mağaza sorumlusu");
    }

    @Test
    void shouldCountTheDailyLimitSeparatelyFromPostings() {
        consent(ConsentType.CV);
        consent(ConsentType.JOB_POSTING);
        for (int i = 0; i < 3; i++) {
            assertThat(send(CV).status()).isEqualTo(201);
        }

        ApiClient.Response fourth = send(CV);

        assertThat(fourth.status()).isEqualTo(429);
        assertThat(fourth.body().path("code").asString()).isEqualTo("CV_LIMIT");
        assertThat(api.post(token, "/v1/me/job-questions", Map.of("posting", CV)).status()).isEqualTo(201);
    }

    @Test
    void shouldReportShortTextAndUnusableOrMissingReplies() {
        consent(ConsentType.CV);
        assertThat(send("çok kısa").body().path("code").asString()).isEqualTo("CV_TOO_SHORT");

        when(generator.generate(any(), any())).thenReturn(List.of());
        ApiClient.Response unusable = send(CV);
        assertThat(unusable.status()).isEqualTo(502);
        assertThat(unusable.body().path("code").asString()).isEqualTo("CV_QUESTIONS_FAILED");

        when(generator.generate(any(), any())).thenThrow(new ClaudeGateway.UnavailableException("down", null));
        assertThat(send(CV).status()).isEqualTo(503);
        assertThat(api.get(token, "/v1/me/cv-questions").body()).isEmpty();
    }
}
