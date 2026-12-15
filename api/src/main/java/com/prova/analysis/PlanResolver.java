package com.prova.analysis;

import com.prova.attempt.Attempt;
import com.prova.content.QuestionRepository;
import com.prova.content.ReadingTextRepository;
import com.prova.scoring.ScoringMode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PlanResolver {

    static final String DEFAULT_ROLE = "GENERAL_HR";
    static final String DEFAULT_LEVEL = "JUNIOR";

    private final ReadingTextRepository readingTexts;
    private final QuestionRepository questions;
    private final ProfileLookup profiles;

    public AnalysisPlan resolve(Attempt attempt) {
        return switch (attempt.getType()) {
            case READING -> new AnalysisPlan(ScoringMode.READING,
                    readingTexts.findById(attempt.getReadingTextId()).orElseThrow().getText(), null, null, null,
                    false);
            case INTERVIEW -> {
                var q = questions.findById(attempt.getQuestionId()).orElseThrow();
                var profile = profiles.find(attempt.getUserId());
                yield new AnalysisPlan(ScoringMode.INTERVIEW, null, q.getText(),
                        profile.role() != null ? profile.role() : q.getRole(),
                        profile.level() != null ? profile.level() : DEFAULT_LEVEL, false);
            }
            case LESSON -> throw new IllegalStateException("Lesson attempts are not supported yet");
        };
    }
}
