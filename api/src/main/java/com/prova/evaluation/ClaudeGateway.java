package com.prova.evaluation;

/** One structured call to Claude. Kept apart from the evaluator so the retry and safety logic is testable. */
public interface ClaudeGateway {

    record Reply(ClaudeEvaluation evaluation, long inputTokens, long outputTokens) {
    }

    /**
     * @return the parsed reply; {@code evaluation} is null when the model refused or stopped early
     * @throws InvalidReplyException when the reply does not match the schema
     * @throws UnavailableException when Claude cannot be reached right now (network, rate limit, overload, 5xx)
     */
    Reply evaluate(String system, String user);

    /** A transient failure; configuration errors (bad key, unknown model) are deliberately not wrapped. */
    class UnavailableException extends RuntimeException {

        public UnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    class InvalidReplyException extends RuntimeException {

        public InvalidReplyException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
