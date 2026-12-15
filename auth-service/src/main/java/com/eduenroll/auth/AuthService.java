package com.eduenroll.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class AuthService {

    private static final Duration RESET_LIFETIME = Duration.ofMinutes(15);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordResetRepository resets;
    private final PasswordEncoder passwords;
    private final JwtTokens tokens;
    private final Clock clock;
    private final boolean exposeReset;
    private final String dummyHash;

    AuthService(UserRepository users, PasswordResetRepository resets, PasswordEncoder passwords,
                JwtTokens tokens, Clock clock, @Value("${auth.expose-reset-token:false}") boolean exposeReset,
                org.springframework.core.env.Environment environment) {
        this.users = users;
        this.resets = resets;
        this.passwords = passwords;
        this.tokens = tokens;
        this.clock = clock;
        this.exposeReset = exposeReset
                && environment.matchesProfiles("dev & !prod");
        this.dummyHash = passwords.encode("Unused login timing password");
    }

    @Transactional
    UserAccount register(String email, String password) {
        return create(email, password, Role.USER);
    }

    @Transactional
    void bootstrapAdmin(String email, String password) {
        if (email.isBlank() && password.isBlank()) {
            return;
        }
        if (email.isBlank() || password.isBlank() || email.length() > 254
                || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Configure a valid admin email and password together");
        }
        validateNewPassword(password);
        Optional<UserAccount> existing = users.findByEmail(normalize(email));
        if (existing.isEmpty()) {
            create(email, password, Role.ADMIN);
        } else if (existing.get().role() != Role.ADMIN) {
            throw new IllegalStateException("Admin email is already registered to a USER");
        }
    }

    private UserAccount create(String email, String password, Role role) {
        validateNewPassword(password);
        String normalized = normalize(email);
        if (users.findByEmail(normalized).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        try {
            return users.saveAndFlush(new UserAccount(normalized, passwords.encode(password), role, clock.instant()));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered", ex);
        }
    }

    @Transactional(readOnly = true)
    JwtTokens.TokenResponse login(String email, String password) {
        UserAccount account = users.findByEmail(normalize(email)).orElse(null);
        boolean matches = password.getBytes(StandardCharsets.UTF_8).length <= 72
                && passwords.matches(password, account == null ? dummyHash : account.passwordHash());
        if (!matches || account == null || !account.enabled()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        return tokens.issue(account);
    }

    @Transactional
    Optional<String> forgotPassword(String email) {
        return users.findByEmail(normalize(email))
                .flatMap(account -> users.lockById(account.id()))
                .filter(UserAccount::enabled)
                .flatMap(account -> {
                    resets.invalidateForUser(account.id());
                    byte[] bytes = new byte[32];
                    RANDOM.nextBytes(bytes);
                    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
                    resets.save(new PasswordResetToken(account.id(), hash(token), clock.instant().plus(RESET_LIFETIME)));
                    return exposeReset && account.role() == Role.USER ? Optional.of(token) : Optional.empty();
                });
    }

    @Transactional
    void resetPassword(String token, String password) {
        validateNewPassword(password);
        String hash = hash(token);
        UserAccount account = resets.findUserId(hash)
                .flatMap(users::lockById)
                .filter(UserAccount::enabled)
                .orElseThrow(AuthService::invalidReset);
        if (resets.consume(hash, clock.instant()) != 1) {
            throw invalidReset();
        }
        account.changePassword(passwords.encode(password));
        resets.invalidateForUser(account.id());
    }

    private static ResponseStatusException invalidReset() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired reset token");
    }

    private static void validateNewPassword(String password) {
        if (password.isBlank() || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 12 characters and at most 72 UTF-8 bytes");
        }
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
