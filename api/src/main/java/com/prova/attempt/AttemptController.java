package com.prova.attempt;

import com.prova.attempt.AttemptDtos.AttemptCreated;
import com.prova.attempt.AttemptDtos.AttemptDetail;
import com.prova.attempt.AttemptDtos.AttemptSummary;
import com.prova.attempt.AttemptDtos.CreateAttemptRequest;
import com.prova.attempt.AttemptDtos.Page;
import com.prova.attempt.AttemptDtos.SubmitRequest;
import com.prova.auth.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/attempts")
@RequiredArgsConstructor
@Tag(name = "attempts")
public class AttemptController {

    private final AttemptService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptCreated create(@Valid @RequestBody CreateAttemptRequest request) {
        return service.create(CurrentUser.id(), request);
    }

    @PostMapping("/{id}/submit")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AttemptSummary submit(@PathVariable UUID id, @Valid @RequestBody(required = false) SubmitRequest request) {
        return service.submit(CurrentUser.id(), id, request == null ? null : request.camera());
    }

    @GetMapping("/comparison")
    public AttemptDtos.Comparison comparison(@RequestParam String questionId) {
        return service.comparison(CurrentUser.id(), questionId);
    }

    @GetMapping("/{id}")
    public AttemptDetail get(@PathVariable UUID id) {
        return service.get(CurrentUser.id(), id);
    }

    @GetMapping
    public Page list(@RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit) {
        return service.list(CurrentUser.id(), cursor, limit);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(CurrentUser.id(), id);
    }
}
