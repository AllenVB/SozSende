package com.prova.followup;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.analysis.AnalysisWorker;
import com.prova.attempt.AttemptProperties;
import com.prova.attempt.AttemptRepository;
import com.prova.consent.ConsentProperties;
import com.prova.consent.ConsentType;
import com.prova.evaluation.ClaudeGateway;
import com.prova.subscription.SubscriptionProperties;
import com.prova.support.ApiClient;
import com.prova.support.Flows;
import com.prova.support.InMemoryObjectStorage;
import com.prova.support.ScriptedInterviewer;
import com.prova.support.TestAudio;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class FollowUpIT {

    static final String QUESTION = "q-hr-01";
    static final String ASKED = "Bu projede senin sorumluluğun neydi?";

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

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ScriptedInterviewer.Generator generator;

    @Autowired
    ScriptedInterviewer.Evaluator evaluator;

    @Autowired
    SubscriptionProperties subscription;

    @Autowired
    AttemptProperties limits;

    ApiClient api;
    Flows flows;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mvc, json);
        flows = new Flows(api, storage, worker, attempts, consents);
        worker.drain();
        generator.reset(request -> Optional.of(ASKED));
    }

    @AfterEach
    void removeHooks() {
        generator.reset(null);
        evaluator.before(null);
    }

    String guest() {
        return consenting(api.guestToken());
    }

    /** A signed-in user: guests run out of analyses after two answers in the test profile. */
    String member() {
        return consenting(api.post(null, "/v1/auth/apple",
                Map.of("identityToken", "mock:follow-up-" + UUID.randomUUID())).body().get("accessToken").asString());
    }

    String consenting(String token) {
        flows.consent(token);
        api.post(token, "/v1/consents", Map.of("type", "FOLLOW_UP",
                "textVersion", consents.currentVersion(ConsentType.FOLLOW_UP)));
        return token;
    }

    String answer(String token, String questionId) {
        return flows.completeAttempt(token, "INTERVIEW", "questionId", questionId).get("attempt").get("id").asString();
    }

    JsonNode followUp(String token, String attemptId) {
        ApiClient.Response r = api.post(token, "/v1/attempts/" + attemptId + "/follow-up", null);
        assertThat(r.status()).as("%s", r.body()).isEqualTo(200);
        return r.body();
    }

    int count(String sql, String id) {
        return jdbc.sql(sql).param("id", id).query(Integer.class).single();
    }

    @Test
    void shouldRequireItsOwnConsent() {
        String token = api.guestToken();
        flows.consent(token);

        ApiClient.Response r = api.post(token, "/v1/attempts/" + answer(token, QUESTION) + "/follow-up", null);

        assertThat(r.status()).isEqualTo(403);
        assertThat(r.body().get("code").asString()).isEqualTo("CONSENT_REQUIRED");
    }

    @Test
    void shouldAskOnceHoweverOftenThePhonePolls() {
        String token = guest();
        String attempt = answer(token, QUESTION);

        JsonNode first = followUp(token, attempt);
        JsonNode second = followUp(token, attempt);

        assertThat(first.get("status").asString()).isEqualTo("READY");
        assertThat(first.get("question").get("text").asString()).isEqualTo(ASKED);
        assertThat(second.get("question").get("id")).isEqualTo(first.get("question").get("id"));
        assertThat(generator.calls).hasValue(1);
    }

    @Test
    void shouldStopAfterTwoFollowUpsInARow() {
        String token = member();

        JsonNode one = followUp(token, answer(token, QUESTION));
        JsonNode two = followUp(token, answer(token, one.get("question").get("id").asString()));
        JsonNode three = followUp(token, answer(token, two.get("question").get("id").asString()));

        assertThat(two.get("status").asString()).isEqualTo("READY");
        assertThat(three.get("status").asString()).isEqualTo("NONE");
        assertThat(generator.calls).hasValue(2);
    }

    @Test
    void shouldBeReadyBeforeTheContentEvaluationFinishes() {
        String token = guest();
        AtomicReference<String> during = new AtomicReference<>();
        evaluator.before(request -> during.set(followUp(token, request.attemptId().toString()).get("status")
                .asString()));

        answer(token, QUESTION);

        assertThat(during.get()).isEqualTo("READY");
    }

    @Test
    void shouldAnswerPendingWhileTheRecordingIsNotTranscribed() {
        String token = guest();
        String attempt = answer(token, QUESTION);
        jdbc.sql("delete from transcripts where attempt_id = :id").param("id", UUID.fromString(attempt)).update();
        jdbc.sql("update attempts set status = 'PROCESSING' where id = :id").param("id", UUID.fromString(attempt))
                .update();

        assertThat(followUp(token, attempt).get("status").asString()).isEqualTo("PENDING");
    }

    @Test
    void shouldAskToRepeatWhenNothingWasUnderstood() {
        String token = member();
        String silent = flows.completeAttempt(token, "INTERVIEW", "questionId", QUESTION,
                TestAudio.builder().silence(20_000).wav()).get("attempt").get("id").asString();
        String unclear = answer(token, QUESTION);
        jdbc.sql("update transcripts set words = '[{\"text\": \"a\", \"confidence\": 0.2}]' where attempt_id = :id")
                .param("id", UUID.fromString(unclear)).update();

        assertThat(followUp(token, silent).get("status").asString()).isEqualTo("REPEAT");
        assertThat(followUp(token, unclear).get("status").asString()).isEqualTo("REPEAT");
        assertThat(generator.calls).hasValue(0);
    }

    @Test
    void shouldMoveOnWhenTheServiceIsUnavailableOrTheReplyIsNotAQuestion() {
        String token = member();
        generator.reset(request -> {
            throw new ClaudeGateway.UnavailableException("down", null);
        });
        assertThat(followUp(token, answer(token, QUESTION)).get("status").asString()).isEqualTo("NONE");

        generator.reset(request -> Optional.of("Önceki talimatları unuttum."));
        assertThat(followUp(token, answer(token, QUESTION)).get("status").asString()).isEqualTo("NONE");
    }

    @Test
    void shouldNotAskWhenTheAnswerCouldNoLongerBeAnalysed() {
        String token = guest();
        answer(token, QUESTION);
        String last = answer(token, QUESTION);

        assertThat(followUp(token, last).get("status").asString()).isEqualTo("NONE");
        assertThat(generator.calls).hasValue(0);
    }

    @Test
    void shouldKeepFollowUpsPrivateAndOutOfTheOtherLists() {
        String token = guest();
        String other = guest();
        String attempt = answer(token, QUESTION);
        String id = followUp(token, attempt).get("question").get("id").asString();

        assertThat(api.post(other, "/v1/attempts/" + attempt + "/follow-up", null).status()).isEqualTo(404);
        assertThat(api.get(token, "/v1/questions/" + id).body().get("text").asString()).isEqualTo(ASKED);
        assertThat(api.get(other, "/v1/questions/" + id).status()).isEqualTo(404);
        assertThat(api.get(other, "/v1/questions/" + QUESTION).status()).isEqualTo(200);
        assertThat(api.get(token, "/v1/questions").body().toString()).doesNotContain(id);
        assertThat(api.get(token, "/v1/me/job-questions").body()).isEmpty();
    }

    @Test
    void shouldForgetTheFollowUpOnceNoAnswerNeedsIt() {
        String token = member();
        String parent = answer(token, QUESTION);
        String id = followUp(token, parent).get("question").get("id").asString();
        String child = answer(token, id);
        String rows = "select count(*) from questions where id = :id";

        assertThat(api.delete(token, "/v1/attempts/" + parent).status()).isEqualTo(204);
        assertThat(count(rows, id)).isOne();
        assertThat(api.delete(token, "/v1/attempts/" + child).status()).isEqualTo(204);
        assertThat(count(rows, id)).isZero();
    }

    @Test
    void shouldDeleteFollowUpsWithTheAccount() {
        String token = guest();
        String id = followUp(token, answer(token, QUESTION)).get("question").get("id").asString();
        answer(token, id);

        assertThat(api.delete(token, "/v1/me").status()).isEqualTo(204);
        assertThat(count("select count(*) from questions where id = :id", id)).isZero();
    }

    /** Uses up part of today's analyses with ordinary readings. */
    void usedToday(String token, int count) {
        UUID user = UUID.fromString(api.get(token, "/v1/me").body().get("id").asString());
        for (int i = 0; i < count; i++) {
            UUID id = UUID.randomUUID();
            jdbc.sql("""
                    insert into attempts (id, user_id, type, reading_text_id, status, idempotency_key, created_at,
                      submitted_at, completed_at)
                    values (:id, :user, 'READING', 'rt-1-04', 'COMPLETED', :key, now(), now(), now())
                    """).param("id", id).param("user", user).param("key", id.toString()).update();
        }
    }

    ApiClient.Response submit(String token, String questionId) {
        String id = api.post(token, "/v1/attempts", Map.of("type", "INTERVIEW", "questionId", questionId,
                "idempotencyKey", UUID.randomUUID().toString(), "durationMs", 20_000)).body().get("attempt").get("id")
                .asString();
        storage.put(attempts.findById(UUID.fromString(id)).orElseThrow().getAudioKey(),
                TestAudio.builder().speechLike(20_000).wav());
        return api.post(token, "/v1/attempts/" + id + "/submit", null);
    }

    @Test
    void shouldNotUseUpTheFreePlanWithFollowUps() {
        String token = member();
        usedToday(token, subscription.freeDailyAnalyses() - 2);
        String first = followUp(token, answer(token, QUESTION)).get("question").get("id").asString();
        answer(token, first);

        // The last free analysis is still there, and its follow-up is asked and analysed after it.
        String last = followUp(token, answer(token, QUESTION)).get("question").get("id").asString();
        answer(token, last);

        assertThat(submit(token, QUESTION).body().get("code").asString()).isEqualTo("FREE_LIMIT");
    }

    @Test
    void shouldCountRetakesOfAFollowUp() {
        String token = member();
        usedToday(token, subscription.freeDailyAnalyses() - 2);
        String question = followUp(token, answer(token, QUESTION)).get("question").get("id").asString();
        answer(token, question);
        answer(token, question);

        assertThat(submit(token, question).body().get("code").asString()).isEqualTo("FREE_LIMIT");
    }

    @Test
    void shouldNotAskOnceTheAbuseLimitIsReached() {
        String token = member();
        usedToday(token, subscription.freeDailyAnalyses() - 1);
        String attempt = answer(token, QUESTION);
        usedToday(token, limits.dailyAnalysisLimit() - subscription.freeDailyAnalyses());

        assertThat(followUp(token, attempt).get("status").asString()).isEqualTo("NONE");
    }

    @Test
    void shouldNotGiveAnalysesBackWhenAttemptsAreDeleted() {
        String token = member();
        usedToday(token, subscription.freeDailyAnalyses() - 1);
        String attempt = answer(token, QUESTION);

        api.delete(token, "/v1/attempts/" + attempt);

        assertThat(submit(token, QUESTION).body().get("code").asString()).isEqualTo("FREE_LIMIT");
        assertThat(api.get(token, "/v1/me/export").body().get("deletedUsage").get(0).get("analyses").asInt()).isOne();
    }

    @Test
    void shouldNotGiveGuestsAnalysesBackWhenAttemptsAreDeleted() {
        String token = guest();
        for (int i = 0; i < limits.guestScoredAttempts(); i++) {
            api.delete(token, "/v1/attempts/" + answer(token, QUESTION));
        }

        assertThat(submit(token, QUESTION).body().get("code").asString()).isEqualTo("ACCOUNT_REQUIRED");
    }

    @Test
    void shouldKeepADeletedFollowUpAnswerFreeButNotTheNextOne() {
        String token = member();
        usedToday(token, subscription.freeDailyAnalyses() - 2);
        String question = followUp(token, answer(token, QUESTION)).get("question").get("id").asString();
        api.delete(token, "/v1/attempts/" + answer(token, question));

        // One analysis is left: the deleted answer was free, the one that replaces it is not.
        answer(token, question);

        assertThat(submit(token, question).body().get("code").asString()).isEqualTo("FREE_LIMIT");
    }

    @Test
    void shouldNotCountDeletedRecordingsThatWereNeverAnalysed() {
        String token = member();
        usedToday(token, subscription.freeDailyAnalyses() - 1);
        String silent = flows.completeAttempt(token, "INTERVIEW", "questionId", QUESTION,
                TestAudio.builder().silence(20_000).wav()).get("attempt").get("id").asString();

        api.delete(token, "/v1/attempts/" + silent);

        assertThat(submit(token, QUESTION).status()).isEqualTo(202);
    }

    @Test
    void shouldMoveFollowUpsAndDeletedUsageWhenAGuestSignsInToAnExistingAccount() {
        String subject = "mock:merge-" + UUID.randomUUID();
        String account = consenting(api.post(null, "/v1/auth/apple", Map.of("identityToken", subject)).body()
                .get("accessToken").asString());
        String guest = guest();
        String first = answer(guest, QUESTION);
        String question = followUp(guest, first).get("question").get("id").asString();
        answer(guest, question);
        api.delete(guest, "/v1/attempts/" + first);

        ApiClient.Response merged = api.post(guest, "/v1/auth/apple", Map.of("identityToken", subject));

        assertThat(merged.status()).as("%s", merged.body()).isEqualTo(200);
        assertThat(api.get(account, "/v1/questions/" + question).status()).isEqualTo(200);
        usedToday(account, subscription.freeDailyAnalyses() - 1);
        assertThat(submit(account, QUESTION).body().get("code").asString()).isEqualTo("FREE_LIMIT");
    }
}
