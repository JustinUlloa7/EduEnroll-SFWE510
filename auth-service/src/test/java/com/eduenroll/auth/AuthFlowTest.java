package com.eduenroll.auth;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:auth_test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "auth.issuer=urn:eduenroll", "auth.expose-reset-token=true"
})
@ActiveProfiles("dev")
class AuthFlowTest {

    private static final String PASSWORD = "original-test-password";
    private static final String NEW_PASSWORD = "replacement-test-password";
    private static final Instant NOW = Instant.now();
    private static RSAPublicKey publicKey;

    @DynamicPropertySource
    static void keys(DynamicPropertyRegistry properties) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        publicKey = (RSAPublicKey) pair.getPublic();
        Path privateFile = pem("PRIVATE KEY", pair.getPrivate().getEncoded());
        Path publicFile = pem("PUBLIC KEY", pair.getPublic().getEncoded());
        properties.add("auth.private-key", privateFile::toString);
        properties.add("auth.public-key", publicFile::toString);
    }

    private static Path pem(String label, byte[] bytes) throws Exception {
        Path file = Files.createTempFile("eduenroll-auth-test-", ".pem");
        file.toFile().deleteOnExit();
        Files.writeString(file, "-----BEGIN " + label + "-----\n"
                + Base64.getEncoder().encodeToString(bytes) + "\n-----END " + label + "-----\n");
        return file;
    }

    @Autowired AuthService auth;
    @Autowired UserRepository users;
    @Autowired PasswordResetRepository resets;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtTokens tokens;
    @MockitoBean Clock clock;

    @BeforeEach
    void setClock() {
        when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void registrationHashesPasswordAndRejectsDuplicateEmail() {
        UserAccount account = auth.register("New@Example.com", PASSWORD);
        assertThat(account.role()).isEqualTo(Role.USER);
        assertThat(account.email()).isEqualTo("new@example.com");
        assertThat(account.passwordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, account.passwordHash())).isTrue();
        assertThatThrownBy(() -> auth.register("NEW@example.com", PASSWORD))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void userAndAdminLoginIssueSignedJwtAndBadPasswordFails() throws Exception {
        auth.register("login@example.com", PASSWORD);
        auth.bootstrapAdmin("administrator@example.com", PASSWORD);
        var decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
        var user = decoder.decode(auth.login("login@example.com", PASSWORD).accessToken());
        var admin = decoder.decode(auth.login("administrator@example.com", PASSWORD).accessToken());
        assertThat(user.getSubject()).isEqualTo("login@example.com");
        assertThat(user.getClaimAsString("role")).isEqualTo("USER");
        assertThat(user.getAudience()).containsExactly("eduenroll-api");
        assertThat(user.getExpiresAt()).isEqualTo(user.getIssuedAt().plusSeconds(3600));
        assertThat(admin.getClaimAsString("role")).isEqualTo("ADMIN");
        assertThat(com.nimbusds.jose.jwk.JWKSet.parse(tokens.publicKeys()).getKeys())
                .singleElement().satisfies(key -> assertThat(key.isPrivate()).isFalse());
        assertThatThrownBy(() -> auth.login("login@example.com", NEW_PASSWORD))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void resetChangesPasswordAndConsumesToken() {
        auth.register("reset@example.com", PASSWORD);
        String token = auth.forgotPassword("reset@example.com").orElseThrow();
        assertThat(token).hasSize(43);
        auth.resetPassword(token, NEW_PASSWORD);
        assertThatThrownBy(() -> auth.resetPassword(token, PASSWORD)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> auth.login("reset@example.com", PASSWORD)).isInstanceOf(ResponseStatusException.class);
        assertThat(auth.login("reset@example.com", NEW_PASSWORD).tokenType()).isEqualTo("Bearer");
    }

    @Test
    void expiredAndSupersededResetTokensAreRejected() {
        auth.register("expire@example.com", PASSWORD);
        String superseded = auth.forgotPassword("expire@example.com").orElseThrow();
        String expired = auth.forgotPassword("expire@example.com").orElseThrow();
        assertThatThrownBy(() -> auth.resetPassword(superseded, NEW_PASSWORD))
                .isInstanceOf(ResponseStatusException.class);
        when(clock.instant()).thenReturn(NOW.plusSeconds(900));
        assertThatThrownBy(() -> auth.resetPassword(expired, NEW_PASSWORD))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void prodAndAdminNeverDiscloseResetTokens() {
        auth.bootstrapAdmin("reset-admin@example.com", PASSWORD);
        assertThat(auth.forgotPassword("reset-admin@example.com")).isEmpty();
        assertThat(auth.forgotPassword("missing@example.com")).isEmpty();
        auth.register("prod@example.com", PASSWORD);
        var environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        var prod = new AuthService(users, resets, passwords, tokens, clock, true, environment);
        assertThat(prod.forgotPassword("prod@example.com")).isEmpty();
    }
}
