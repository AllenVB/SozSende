package com.prova.content;

import com.prova.auth.CurrentUser;
import com.prova.content.ContentService.QuestionDto;
import com.prova.content.ContentService.ReadingTextDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "content")
public class ContentController {

    private final ContentService content;

    @GetMapping("/v1/reading-texts")
    public List<ReadingTextDto> readingTexts(@RequestParam(required = false) Integer level) {
        return content.readingTexts(level);
    }

    @GetMapping("/v1/questions")
    public List<QuestionDto> questions(@RequestParam(required = false) Role role,
            @RequestParam(required = false) Integer difficulty) {
        return content.questions(role, difficulty);
    }

    @GetMapping("/v1/questions/{id}")
    public QuestionDto question(@PathVariable String id) {
        return content.question(CurrentUser.id(), id);
    }
}
