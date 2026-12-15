package com.eduenroll.auth;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

@Component
class JwtTokens {

    private static final Duration LIFETIME = Duration.ofHours(1);

    private final RSAKey key;
    private final JwtEncoder encoder;
    private final String issuer;
    private final Clock clock;

    JwtTokens(@Value("${auth.private-key}") String privatePath,
              @Value("${auth.public-key}") String publicPath,
              @Value("${auth.issuer}") String issuer, Clock clock) throws IOException, GeneralSecurityException, com.nimbusds.jose.JOSEException {
        if (privatePath.isBlank() || publicPath.isBlank()) {
            throw new IllegalArgumentException("Set JWT_PRIVATE_KEY_PATH and JWT_PUBLIC_KEY_PATH");
        }
        KeyFactory factory = KeyFactory.getInstance("RSA");
        RSAPrivateKey privateKey = (RSAPrivateKey) factory.generatePrivate(
                new PKCS8EncodedKeySpec(readPem(privatePath, "PRIVATE KEY")));
        RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(
                new X509EncodedKeySpec(readPem(publicPath, "PUBLIC KEY")));
        if (publicKey.getModulus().bitLength() < 2048 || !publicKey.getModulus().equals(privateKey.getModulus())) {
            throw new IllegalArgumentException("Configure a matching RSA key pair of at least 2048 bits");
        }
        RSAKey publicJwk = new RSAKey.Builder(publicKey).build();
        this.key = new RSAKey.Builder(publicKey).privateKey(privateKey)
                .keyID(publicJwk.computeThumbprint().toString()).build();
        this.encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        this.issuer = issuer;
        this.clock = clock;
    }

    TokenResponse issue(UserAccount user) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user.email())
                .audience(List.of("eduenroll-api"))
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .claim("role", user.role().name())
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.getKeyID()).build();
        return new TokenResponse(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(),
                "Bearer", LIFETIME.toSeconds());
    }

    Map<String, Object> publicKeys() {
        return new JWKSet(key.toPublicJWK()).toJSONObject();
    }

    private static byte[] readPem(String path, String label) throws IOException {
        return Base64.getMimeDecoder().decode(Files.readString(Path.of(path))
                .replace("-----BEGIN " + label + "-----", "")
                .replace("-----END " + label + "-----", ""));
    }

    record TokenResponse(String accessToken, String tokenType, long expiresIn) {}
}
