package com.prova.evaluation;

import java.util.Optional;

public interface AnswerEvaluator {

    /** Empty when the content could not be measured; the criterion then shows "ölçülmedi". */
    Optional<EvaluationResult> evaluate(EvaluationRequest request);

    String id();

    /** Model name stored with the evaluation, null for the mock. */
    String model();

    /** Name of the external processor for the consent screen; null when none. */
    String processorName();

    String promptVersion();
}
