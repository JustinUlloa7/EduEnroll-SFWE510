package com.eduenroll.auth;

import java.time.Instant;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
class AuthController {

    private final AuthService auth;
    private final JwtTokens tokens;

    AuthController(AuthService auth, JwtTokens tokens) {
        this.auth = auth;
        this.tokens = tokens;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserResponse register(@Valid @RequestBody Credentials request) {
        UserAccount account = auth.register(request.email(), request.password());
        return new UserResponse(account.id(), account.email(), account.role(), account.enabled(), account.createdAt());
    }

    @PostMapping("/login")
    ResponseEntity<JwtTokens.TokenResponse> login(@Valid @RequestBody Credentials request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(auth.login(request.email(), request.password()));
    }

    @PostMapping("/forgot-password")
    ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody EmailRequest request) {
        String message = "If the account is eligible, password reset instructions are available";
        Map<String, String> body = auth.forgotPassword(request.email())
                .map(token -> Map.of("message", message, "resetToken", token))
                .orElseGet(() -> Map.of("message", message));
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(body);
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@Valid @RequestBody ResetRequest request) {
        auth.resetPassword(request.resetToken(), request.newPassword());
    }

    @GetMapping("/jwks")
    Map<String, Object> publicKeys() {
        return tokens.publicKeys();
    }

    record Credentials(@NotBlank @Email @Size(max = 254) String email,
                       @NotBlank @Size(max = 72) String password) {}
    record EmailRequest(@NotBlank @Email @Size(max = 254) String email) {}
    record ResetRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String resetToken,
                        @NotBlank @Size(min = 12, max = 72) String newPassword) {}
    record UserResponse(Long id, String email, Role role, boolean enabled, Instant createdAt) {}
}
