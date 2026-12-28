package com.prova.content;

import com.prova.common.ApiException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class ContentService {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() { };

    private final ReadingTextRepository readingTexts;
    private final QuestionRepository questions;
    private final JsonMapper json;

    public record ReadingTextDto(String id, int level, String title, String text, int wordCount, String reviewStatus) {
    }

    public record QuestionDto(String id, String role, int difficulty, String text, List<String> expectedPoints,
            int prepSeconds, String reviewStatus) {
    }

    @Transactional(readOnly = true)
    public List<ReadingTextDto> readingTexts(Integer level) {
        List<ReadingText> list = level == null ? readingTexts.findAllByOrderByLevelAscIdAsc()
                : readingTexts.findByLevelOrderByIdAsc(level.shortValue());
        return list.stream().map(t -> new ReadingTextDto(t.getId(), t.getLevel(), t.getTitle(), t.getText(),
                t.getWordCount(), t.getReviewStatus())).toList();
    }

    @Transactional(readOnly = true)
    public List<QuestionDto> questions(Role role, Integer difficulty) {
        return questions.search(role == null ? null : role.name(), difficulty == null ? null : difficulty.shortValue())
                .stream().map(this::dto).toList();
    }

    /** A bank question or one of the user's own; someone else's is reported as missing. */
    @Transactional(readOnly = true)
    public QuestionDto question(UUID userId, String id) {
        return questions.findById(id).filter(q -> q.getOwnerUserId() == null || q.getOwnerUserId().equals(userId))
                .map(this::dto).orElseThrow(() -> ApiException.notFound("Question"));
    }

    private QuestionDto dto(Question q) {
        return new QuestionDto(q.getId(), q.getRole(), q.getDifficulty(), q.getText(),
                json.readValue(q.getExpectedPointsJson(), STRING_LIST), q.getPrepSeconds(), q.getReviewStatus());
    }
}
