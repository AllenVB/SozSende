package com.prova.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClaudeAnswerEvaluatorTest {

    static final EvaluationRequest REQUEST = new EvaluationRequest(UUID.randomUUID(), "SOFTWARE", "JUNIOR",
            "Üzerinde çalıştığın bir projeyi anlatır mısın?",
            "Son projemde ödeme sistemini yeniden yazdım ve hata oranı yarıya indi.");

    static ClaudeEvaluation valid(int each) {
        return new ClaudeEvaluation(each, each, each, each, each,
                List.of(new ClaudeEvaluation.Item("Sonucu belirttin.", "hata oranı yarıya indi")),
                List.of(new ClaudeEvaluation.Item("Rolünü netleştir.", "ödeme sistemini yeniden yazdım")),
                "Son projemde ödeme sistemini yeniden yazdım. [kullandığın teknolojiyi ekle]");
    }

    /** Stands for a refused or truncated reply, which the gateway reports with a null evaluation. */
    static final Object REFUSED = new Object();

    /** Plays back scripted replies: evaluations, exceptions to throw, or {@link #REFUSED}. */
    static final class ScriptedGateway implements ClaudeGateway {
        final Deque<Object> replies = new ArrayDeque<>();
        int calls;
        String lastUser;

        ScriptedGateway(Object... replies) {
            for (Object r : replies) {
                this.replies.add(r);
            }
        }

        @Override
        public Reply evaluate(String system, String user) {
            calls++;
            lastUser = user;
            Object next = replies.poll();
            if (next instanceof RuntimeException e) {
                throw e;
            }
            return new Reply(next == REFUSED ? null : (ClaudeEvaluation) next, 100, 50);
        }
    }

    static ClaudeGateway.InvalidReplyException invalid() {
        return new ClaudeGateway.InvalidReplyException("bad", null);
    }

    @Test
    void shouldReturnScoresWhenFirstReplyIsValid() {
        ScriptedGateway gateway = new ScriptedGateway(valid(15));
        int[] usage = {0};

        var result = new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> usage[0]++).evaluate(REQUEST);

        assertThat(result).isPresent();
        assertThat(result.get().scores().total()).isEqualTo(75);
        assertThat(gateway.calls).isEqualTo(1);
        assertThat(usage[0]).isEqualTo(1);
    }

    @Test
    void shouldRetryOnceWhenReplyDoesNotMatchSchema() {
        ScriptedGateway gateway = new ScriptedGateway(invalid(), valid(12));

        var result = new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> { }).evaluate(REQUEST);

        assertThat(result).isPresent();
        assertThat(gateway.calls).isEqualTo(2);
    }

    @Test
    void shouldGiveUpAfterSecondInvalidReply() {
        ScriptedGateway gateway = new ScriptedGateway(invalid(), invalid(), valid(20));

        var result = new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> { }).evaluate(REQUEST);

        assertThat(result).isEmpty();
        assertThat(gateway.calls).isEqualTo(2);
    }

    @Test
    void shouldKeepTheSpeechScoreWhenClaudeIsUnavailable() {
        ScriptedGateway gateway = new ScriptedGateway(new ClaudeGateway.UnavailableException("down", null),
                new ClaudeGateway.UnavailableException("down", null));

        var result = new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> { }).evaluate(REQUEST);

        assertThat(result).isEmpty();
        assertThat(gateway.calls).isEqualTo(2);
    }

    @Test
    void shouldRecoverWhenClaudeIsUnavailableOnlyOnce() {
        ScriptedGateway gateway = new ScriptedGateway(new ClaudeGateway.UnavailableException("blip", null),
                valid(15));

        var result = new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> { }).evaluate(REQUEST);

        assertThat(result).isPresent();
    }

    @Test
    void shouldNotHideConfigurationErrors() {
        ScriptedGateway gateway = new ScriptedGateway(new IllegalStateException("bad api key"));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> { }).evaluate(REQUEST))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldTreatRefusalAsUnusableAndRetry() {
        ScriptedGateway gateway = new ScriptedGateway(REFUSED, REFUSED);

        var result = new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> { }).evaluate(REQUEST);

        assertThat(result).isEmpty();
        assertThat(gateway.calls).isEqualTo(2);
    }

    @Test
    void shouldClampScoresOutsideTheSchemaRange() {
        ScriptedGateway gateway = new ScriptedGateway(valid(100));

        var result = new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> { }).evaluate(REQUEST);

        assertThat(result.orElseThrow().scores().total()).isEqualTo(100);
    }

    @Test
    void shouldNotCallTheModelForAnEmptyAnswer() {
        ScriptedGateway gateway = new ScriptedGateway(valid(10));
        EvaluationRequest empty = new EvaluationRequest(null, "SALES", "JUNIOR", "Soru?", "  ");

        assertThat(new ClaudeAnswerEvaluator(gateway, "m", (r, in, out) -> { }).evaluate(empty)).isEmpty();
        assertThat(gateway.calls).isZero();
    }
}
