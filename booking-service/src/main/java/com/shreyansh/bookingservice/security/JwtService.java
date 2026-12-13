package com.shreyansh.bookingservice.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

/**
 * Verifies user tokens issued by the Hostel Service. It never issues tokens.
 *
 * <p>Compatible with the Hostel Service's JwtService: HMAC key derived from the UTF-8 bytes of the
 * shared secret (not Base64-decoded), subject = user e-mail, custom claim "role". Signature and
 * expiry are checked by the parser. Tokens whose role is not STUDENT, OWNER or ADMIN are rejected,
 * so any other kind of token can never authenticate here.
 */
@Component
public class JwtService {

    static final int MIN_SECRET_BYTES = 32;
    private static final Set<String> ALLOWED_ROLES = Set.of("STUDENT", "OWNER", "ADMIN");

    private final SecretKey signingKey;

    public JwtService(@Value("${jwt.secret}") String secret) {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "jwt.secret must be at least " + MIN_SECRET_BYTES
                            + " bytes. Set JWT_SECRET to the same value the Hostel Service uses.");
        }
        this.signingKey = Keys.hmacShaKeyFor(bytes);
    }

    /** Verified identity from a token, or empty if the token is invalid, expired or unusable. */
    public Optional<TokenClaims> parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String email = claims.getSubject();
            String role = claims.get("role", String.class);

            if (email == null || email.isBlank() || role == null || !ALLOWED_ROLES.contains(role)) {
                return Optional.empty();
            }
            return Optional.of(new TokenClaims(email, role));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public record TokenClaims(String email, String role) {
    }
}
