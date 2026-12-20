package com.prova.consent;

import com.prova.evaluation.AnswerEvaluator;
import com.prova.jobposting.JobQuestionGenerator;
import com.prova.stt.SpeechToTextProvider;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Names of the external services that currently receive user data, shown in the consent screen. */
@Component
@RequiredArgsConstructor
public class ProcessorRegistry {

    private final SpeechToTextProvider stt;
    private final AnswerEvaluator evaluator;
    private final JobQuestionGenerator jobQuestions;

    public List<String> names() {
        return java.util.stream.Stream.of(stt.processorName(), evaluator.processorName())
                .filter(java.util.Objects::nonNull).distinct().toList();
    }

    /** Services that receive a pasted job posting. */
    public List<String> jobPostingNames() {
        String name = jobQuestions.processorName();
        return name == null ? List.of() : List.of(name);
    }
}
