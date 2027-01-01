package com.prova.progress;

import com.prova.auth.CurrentUser;
import com.prova.progress.ProgressDtos.ProgressView;
import com.prova.progress.ProgressDtos.UnitView;
import com.prova.progress.SessionDtos.QuestionHistoryItem;
import com.prova.progress.SessionDtos.SessionReport;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "progress")
public class ProgressController {

    private final ProgressService service;
    private final SessionService sessions;

    /** The lesson path with the caller's state per lesson (locked, open, completed). */
    @GetMapping("/v1/units")
    public List<UnitView> units() {
        return service.units(CurrentUser.id());
    }

    @GetMapping("/v1/progress")
    public ProgressView progress() {
        return service.progress(CurrentUser.id());
    }

    /** All answers of one prova together; the id is the one the app sent with each answer. */
    @GetMapping("/v1/sessions/{id}")
    public SessionReport session(@PathVariable UUID id) {
        return sessions.report(CurrentUser.id(), id);
    }

    /** Lets the app ask unseen questions first and bring weak ones back. */
    @GetMapping("/v1/me/question-history")
    public List<QuestionHistoryItem> questionHistory() {
        return sessions.questionHistory(CurrentUser.id());
    }
}
