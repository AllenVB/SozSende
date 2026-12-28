package com.prova.followup;

import com.prova.auth.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "follow-up")
public class FollowUpController {

    private final FollowUpService service;

    /** Safe to repeat: the phone calls it until the status is no longer PENDING. */
    @PostMapping("/v1/attempts/{id}/follow-up")
    public FollowUpService.FollowUp next(@PathVariable UUID id) {
        return service.next(CurrentUser.id(), id);
    }
}
