package com.shreyansh.hostelfinderbackend.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceTokenVerifierTest {

    private static final String SECRET = "unit-test-service-secret-comfortably-longer-than-32-bytes";
    private static final String OTHER_SECRET = "a-different-secret-that-is-also-longer-than-32-bytes!!";

    private final ServiceTokenVerifier verifier = new ServiceTokenVerifier(SECRET);

    private String token(String secret, String issuer, String audience, String scope,
                         Instant issuedAt, Instant expiresAt) {
        var builder = Jwts.builder()
                .issuer(issuer)
                .subject(issuer)
                .audience().add(audience).and()
                .expiration(Date.from(expiresAt));
        if (scope != null) {
            builder.claim("scope", scope);
        }
        if (issuedAt != null) {
            builder.issuedAt(Date.from(issuedAt));
        }
        return builder.signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private String validToken() {
        Instant now = Instant.now();
        return token(SECRET, "booking-service", "hostel-service", "rooms", now, now.plusSeconds(60));
    }

    @Test
    void isValid_acceptsATokenWithTheRightIssuerAudienceScopeAndLifetime() {
        assertTrue(verifier.isValid(validToken()));
    }

    @Test
    void isValid_rejectsATokenSignedWithAnotherSecret() {
        Instant now = Instant.now();
        String token = token(OTHER_SECRET, "booking-service", "hostel-service", "rooms", now, now.plusSeconds(60));
        assertFalse(verifier.isValid(token));
    }

    @Test
    void isValid_rejectsWrongIssuerAudienceOrScope() {
        Instant now = Instant.now();
        Instant later = now.plusSeconds(60);
        assertFalse(verifier.isValid(token(SECRET, "someone-else", "hostel-service", "rooms", now, later)));
        assertFalse(verifier.isValid(token(SECRET, "booking-service", "another-service", "rooms", now, later)));
        assertFalse(verifier.isValid(token(SECRET, "booking-service", "hostel-service", "admin", now, later)));
        assertFalse(verifier.isValid(token(SECRET, "booking-service", "hostel-service", null, now, later)));
    }

    @Test
    void isValid_rejectsAnExpiredToken() {
        Instant now = Instant.now();
        String token = token(SECRET, "booking-service", "hostel-service", "rooms",
                now.minusSeconds(300), now.minusSeconds(120));
        assertFalse(verifier.isValid(token));
    }

    @Test
    void isValid_rejectsATokenThatLivesTooLongOrHasNoIssueTime() {
        Instant now = Instant.now();
        String longLived = token(SECRET, "booking-service", "hostel-service", "rooms",
                now, now.plus(Duration.ofHours(1)));
        String noIssueTime = token(SECRET, "booking-service", "hostel-service", "rooms",
                null, now.plusSeconds(60));
        assertFalse(verifier.isValid(longLived));
        assertFalse(verifier.isValid(noIssueTime));
    }

    @Test
    void isValid_rejectsGarbage() {
        assertFalse(verifier.isValid("not-a-jwt"));
        assertFalse(verifier.isValid(""));
        assertFalse(verifier.isValid("a.b.c"));
    }

    @Test
    void withoutASecret_everyTokenIsRefused() {
        ServiceTokenVerifier unconfigured = new ServiceTokenVerifier("");
        assertFalse(unconfigured.isValid(validToken()));
        assertFalse(new ServiceTokenVerifier(null).isValid(validToken()));
    }

    @Test
    void aTooShortSecretStopsStartup() {
        assertThrows(IllegalStateException.class, () -> new ServiceTokenVerifier("too-short"));
    }
}
