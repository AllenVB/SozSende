package com.prova.content;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.analysis.AnalysisWorker;
import com.prova.attempt.AttemptRepository;
import com.prova.consent.ConsentProperties;
import com.prova.support.ApiClient;
import com.prova.support.Flows;
import com.prova.support.InMemoryObjectStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class QuestionsIT {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    InMemoryObjectStorage storage;

    @Autowired
    AnalysisWorker worker;

    @Autowired
    AttemptRepository attempts;

    @Autowired
    ConsentProperties consents;

    ApiClient api;
    Flows flows;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
        flows = new Flows(api, storage, worker, attempts, consents);
        worker.drain();
    }

    @Test
    void shouldListAllQuestionsWithExpectedPoints() {
        JsonNode all = api.get(api.guestToken(), "/v1/questions").body();

        assertThat(all).hasSize(90);
        assertThat(all.get(0).get("expectedPoints")).hasSize(3);
    }

    @Test
    void shouldFilterByRoleAndDifficulty() {
        String token = api.guestToken();

        JsonNode software = api.get(token, "/v1/questions?role=SOFTWARE").body();
        JsonNode easyHr = api.get(token, "/v1/questions?role=GENERAL_HR&difficulty=1").body();

        assertThat(software).hasSize(15);
        assertThat(software.valueStream()).allMatch(q -> q.get("role").asString().equals("SOFTWARE"));
        assertThat(easyHr.valueStream())
                .allMatch(q -> q.get("role").asString().equals("GENERAL_HR") && q.get("difficulty").asInt() == 1)
                .isNotEmpty();
    }

    @Test
    void shouldRejectUnknownRole() {
        assertThat(api.get(api.guestToken(), "/v1/questions?role=ASTRONAUT").status()).isEqualTo(400);
    }

    @Test
    void shouldScoreInterviewAnswerWithContentEvaluation() {
        String token = api.guestToken();
        flows.consent(token);

        JsonNode detail = flows.completeAttempt(token, "INTERVIEW", "questionId", "q-hr-01");

        assertThat(detail.get("attempt").get("status").asString()).isEqualTo("COMPLETED");
        JsonNode result = detail.get("result");
        assertThat(result.get("criteria").valueStream().map(c -> c.get("criterion").asString()))
                .contains("CONTENT");
        assertThat(result.get("evaluation")).isNotNull();
        assertThat(result.get("evaluation").get("improvedAnswer").asString()).isNotBlank();
    }

    @Test
    void shouldCompareFirstAndLatestAnswerToSameQuestion() {
        String token = api.guestToken();
        flows.consent(token);
        String first = flows.completeAttempt(token, "INTERVIEW", "questionId", "q-hr-02").get("attempt").get("id")
                .asString();
        JsonNode beforeSecond = api.get(token, "/v1/attempts/comparison?questionId=q-hr-02").body();
        String second = flows.completeAttempt(token, "INTERVIEW", "questionId", "q-hr-02").get("attempt").get("id")
                .asString();

        JsonNode comparison = api.get(token, "/v1/attempts/comparison?questionId=q-hr-02").body();

        assertThat(beforeSecond.get("completedCount").asInt()).isEqualTo(1);
        assertThat(beforeSecond.get("latest").isNull()).isTrue();
        assertThat(comparison.get("completedCount").asInt()).isEqualTo(2);
        assertThat(comparison.get("first").get("attempt").get("id").asString()).isEqualTo(first);
        assertThat(comparison.get("latest").get("attempt").get("id").asString()).isEqualTo(second);
        assertThat(api.get(api.guestToken(), "/v1/attempts/comparison?questionId=q-hr-02").body()
                .get("completedCount").asInt()).as("other users see nothing").isZero();
    }
}
