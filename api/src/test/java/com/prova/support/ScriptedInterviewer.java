package com.prova.support;

import com.prova.evaluation.AnswerEvaluator;
import com.prova.evaluation.EvaluationRequest;
import com.prova.evaluation.EvaluationResult;
import com.prova.evaluation.MockAnswerEvaluator;
import com.prova.followup.FollowUpGenerator;
import com.prova.followup.MockFollowUpGenerator;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The default mocks with test hooks. Shared by all integration tests, so using them does not cost a second
 * application context the way per-class mock beans would.
 */
public final class ScriptedInterviewer {

    private ScriptedInterviewer() {
    }

    public static final class Generator implements FollowUpGenerator {

        private final MockFollowUpGenerator real = new MockFollowUpGenerator();
        public final AtomicInteger calls = new AtomicInteger();
        private volatile Function<Request, Optional<String>> script;

        public void reset(Function<Request, Optional<String>> next) {
            calls.set(0);
            script = next;
        }

        @Override
        public Optional<String> generate(Request request) {
            calls.incrementAndGet();
            return script == null ? real.generate(request) : script.apply(request);
        }

        @Override
        public String processorName() {
            return null;
        }
    }

    public static final class Evaluator implements AnswerEvaluator {

        private final MockAnswerEvaluator real = new MockAnswerEvaluator();
        private volatile Consumer<EvaluationRequest> before;

        /** Runs while the evaluation is in progress; null removes the hook. */
        public void before(Consumer<EvaluationRequest> hook) {
            before = hook;
        }

        @Override
        public Optional<EvaluationResult> evaluate(EvaluationRequest request) {
            if (before != null) {
                before.accept(request);
            }
            return real.evaluate(request);
        }

        @Override
        public String id() {
            return real.id();
        }

        @Override
        public String model() {
            return real.model();
        }

        @Override
        public String processorName() {
            return real.processorName();
        }

        @Override
        public String promptVersion() {
            return real.promptVersion();
        }
    }
}
