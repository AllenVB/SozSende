package com.prova.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
@Tag(name = "auth")
public class AuthController {

    private final AuthService authService;
    private final TokenService tokenService;
    private final EmailCodeService emailCodes;

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record AppleRequest(@NotBlank @Size(max = 4096) String identityToken) {
    }

    public record CodeRequest(@NotBlank @Email @Size(max = 320) String email) {
    }

    public record VerifyRequest(@NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(max = 12) String code) {
    }

    @PostMapping("/guest")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenPair guest() {
        return authService.createGuest();
    }

    @PostMapping("/refresh")
    public TokenPair refresh(@Valid @RequestBody RefreshRequest request) {
        return tokenService.refresh(request.refreshToken());
    }

    @PostMapping("/apple")
    @Operation(description = "Send the guest's access token too, so its data moves to the account.")
    public TokenPair apple(@Valid @RequestBody AppleRequest request) {
        return authService.signInWithApple(request.identityToken(), CurrentUser.optionalId());
    }

    @PostMapping("/email/request-code")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestCode(@Valid @RequestBody CodeRequest request) {
        emailCodes.requestCode(request.email());
    }

    @PostMapping("/email/verify")
    @Operation(description = "Send the guest's access token too, so its data moves to the account.")
    public TokenPair verify(@Valid @RequestBody VerifyRequest request) {
        return authService.signInWithEmail(request.email(), request.code(), CurrentUser.optionalId());
    }
}
