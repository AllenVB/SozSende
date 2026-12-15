package com.prova.user;

import com.prova.auth.CurrentUser;
import com.prova.common.ApiException;
import com.prova.consent.ConsentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "me")
public class MeController {

    private final UserRepository users;
    private final ConsentService consents;

    public record Me(UUID id, boolean guest, String email, boolean appleLinked,
            List<ConsentService.ConsentView> consents) {
    }

    @GetMapping("/v1/me")
    public Me me() {
        UUID id = CurrentUser.id();
        User user = users.findById(id).filter(u -> !u.isDeleted())
                .orElseThrow(() -> ApiException.notFound("User"));
        return new Me(user.getId(), user.isGuest(), user.getEmail(), user.getAppleSub() != null,
                consents.history(id));
    }
}
