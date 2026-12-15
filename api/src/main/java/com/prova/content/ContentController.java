package com.prova.content;

import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "content")
public class ContentController {

    private final ReadingTextRepository readingTexts;

    public record ReadingTextDto(String id, int level, String title, String text, int wordCount, String reviewStatus) {

        static ReadingTextDto of(ReadingText t) {
            return new ReadingTextDto(t.getId(), t.getLevel(), t.getTitle(), t.getText(), t.getWordCount(),
                    t.getReviewStatus());
        }
    }

    @GetMapping("/v1/reading-texts")
    @Transactional(readOnly = true)
    public List<ReadingTextDto> readingTexts(@RequestParam(required = false) Integer level) {
        List<ReadingText> list = level == null ? readingTexts.findAllByOrderByLevelAscIdAsc()
                : readingTexts.findByLevelOrderByIdAsc(level.shortValue());
        return list.stream().map(ReadingTextDto::of).toList();
    }
}
