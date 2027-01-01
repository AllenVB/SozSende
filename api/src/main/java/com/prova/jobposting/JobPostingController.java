package com.prova.jobposting;

import com.prova.auth.CurrentUser;
import com.prova.content.ContentService.QuestionDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "job-posting")
public class JobPostingController {

    private final JobPostingService service;
    private final com.prova.analysis.ProfileLookup profiles;

    /** Length is checked in the service against the configured limits; this only bounds the request body. */
    public record CreateRequest(@NotBlank @Size(max = 20_000) String posting) {
    }

    public record CreateFromCvRequest(@NotBlank @Size(max = 20_000) String cv) {
    }

    @PostMapping("/v1/me/job-questions")
    @ResponseStatus(HttpStatus.CREATED)
    public List<QuestionDto> create(@Valid @RequestBody CreateRequest request) {
        return create(QuestionSource.JOB_POSTING, request.posting());
    }

    @GetMapping("/v1/me/job-questions")
    public List<QuestionDto> list(@RequestParam(defaultValue = "false") boolean latest) {
        return service.list(CurrentUser.id(), QuestionSource.JOB_POSTING, latest);
    }

    @PostMapping("/v1/me/cv-questions")
    @ResponseStatus(HttpStatus.CREATED)
    public List<QuestionDto> createFromCv(@Valid @RequestBody CreateFromCvRequest request) {
        return create(QuestionSource.CV, request.cv());
    }

    @GetMapping("/v1/me/cv-questions")
    public List<QuestionDto> listFromCv(@RequestParam(defaultValue = "false") boolean latest) {
        return service.list(CurrentUser.id(), QuestionSource.CV, latest);
    }

    private List<QuestionDto> create(QuestionSource source, String text) {
        var profile = profiles.find(CurrentUser.id());
        String role = profile.role() != null ? profile.role() : "GENERAL_HR";
        return service.create(CurrentUser.id(), source, text, role);
    }
}
