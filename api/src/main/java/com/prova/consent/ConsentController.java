package com.prova.consent;

import com.prova.auth.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "consents")
public class ConsentController {

    private final ConsentService consentService;
    private final ConsentProperties properties;
    private final ProcessorRegistry processors;

    public record GrantRequest(@NotNull ConsentType type, @NotBlank String textVersion) {
    }

    public record ConsentRequirement(ConsentType type, String currentVersion, List<String> processors) {
    }

    @PostMapping("/v1/consents")
    @ResponseStatus(HttpStatus.CREATED)
    public ConsentService.ConsentView grant(@Valid @RequestBody GrantRequest request) {
        return consentService.grant(CurrentUser.id(), request.type(), request.textVersion());
    }

    @DeleteMapping("/v1/consents/{type}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable ConsentType type) {
        consentService.revoke(CurrentUser.id(), type);
    }

    /** Public: which version must be accepted and which named services receive the data. */
    @GetMapping("/v1/legal/consents")
    public List<ConsentRequirement> requirements() {
        return List.of(
                new ConsentRequirement(ConsentType.AUDIO_PROCESSING,
                        properties.currentVersion(ConsentType.AUDIO_PROCESSING), processors.names()),
                new ConsentRequirement(ConsentType.JOB_POSTING, properties.currentVersion(ConsentType.JOB_POSTING),
                        processors.ownQuestionNames()),
                new ConsentRequirement(ConsentType.CV, properties.currentVersion(ConsentType.CV),
                        processors.ownQuestionNames()),
                new ConsentRequirement(ConsentType.FOLLOW_UP, properties.currentVersion(ConsentType.FOLLOW_UP),
                        processors.followUpNames()));
    }
}
