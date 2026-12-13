package com.shreyansh.hostelfinderbackend.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Checks the short-lived token the Booking Service sends to /internal/** endpoints.
 *
 * It is signed with SERVICE_TOKEN_SECRET, which is deliberately not the secret used for user
 * tokens, so a user token can never pass here and a service token can never pass as a user token.
 * The issuer, audience and scope must match, and the token must be short-lived.
 *
 * If SERVICE_TOKEN_SECRET is not configured, every token is refused (internal endpoints stay
 * closed) and the rest of the service works as before.
 */
@Component
public class ServiceTokenVerifier {

    static final String ISSUER = "booking-service";
    static final String AUDIENCE = "hostel-service";
    static final String SCOPE = "rooms";
    static final int MIN_SECRET_BYTES = 32;
    static final long MAX_LIFETIME_MILLIS = 5 * 60 * 1000L;

    private static final Logger log = LoggerFactory.getLogger(ServiceTokenVerifier.class);

    private final SecretKey key;

    public ServiceTokenVerifier(@Value("${service-token.secret:}") String secret) {
        if (secret == null || secret.isBlank()) {
            this.key = null;
            log.warn("SERVICE_TOKEN_SECRET is not set: /internal endpoints will refuse every request.");
        } else {
            byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < MIN_SECRET_BYTES) {
                throw new IllegalStateException(
                        "service-token.secret must be at least " + MIN_SECRET_BYTES + " bytes.");
            }
            this.key = Keys.hmacShaKeyFor(bytes);
        }
    }

    public boolean isValid(String token) {
        if (key == null) {
            return false;
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(ISSUER)
                    .requireAudience(AUDIENCE)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Date issuedAt = claims.getIssuedAt();
            Date expiration = claims.getExpiration();
            if (issuedAt == null || expiration == null
                    || expiration.getTime() - issuedAt.getTime() > MAX_LIFETIME_MILLIS) {
                return false;
            }
            return SCOPE.equals(claims.get("scope", String.class));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}
