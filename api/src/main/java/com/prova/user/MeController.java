package com.prova.user;

import com.prova.auth.CurrentUser;
import com.prova.privacy.AccountDeletionService;
import com.prova.privacy.AccountService;
import com.prova.privacy.AccountService.Me;
import com.prova.privacy.AccountService.ProfileView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/me")
@RequiredArgsConstructor
@Tag(name = "me")
public class MeController {

    private final AccountService accounts;
    private final AccountDeletionService deletion;

    @GetMapping
    public Me me() {
        return accounts.me(CurrentUser.id());
    }

    @PatchMapping("/profile")
    @Operation(description = "Replaces the whole profile; a null field is cleared.")
    public ProfileView updateProfile(@RequestBody ProfileView profile) {
        return accounts.updateProfile(CurrentUser.id(), profile);
    }

    /** {@code appleAuthorizationCode}: a fresh Sign in with Apple code, required when an Apple ID is linked. */
    public record DeleteRequest(@Size(max = 4096) String appleAuthorizationCode) {
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(description = "Deletes the account, all its data and all recordings in storage. When an Apple ID is "
            + "linked, send a fresh authorization code: Apple's authorization is revoked first and nothing is "
            + "deleted if that fails.")
    public void delete(@Valid @RequestBody(required = false) DeleteRequest request) {
        deletion.delete(CurrentUser.id(), request == null ? null : request.appleAuthorizationCode());
    }

    @DeleteMapping("/recordings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(description = "Deletes all raw recordings of finished attempts; scores and transcripts stay.")
    public void deleteRecordings() {
        accounts.deleteRecordings(CurrentUser.id());
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"prova-verilerim.json\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(accounts.export(CurrentUser.id()));
    }
}
