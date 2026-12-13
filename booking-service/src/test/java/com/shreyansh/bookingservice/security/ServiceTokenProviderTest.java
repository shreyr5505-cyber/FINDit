package com.shreyansh.bookingservice.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceTokenProviderTest {

    private static final String SECRET = "unit-test-service-secret-comfortably-longer-than-32-bytes";
    private static final String USER_SECRET = "the-user-token-secret-which-must-never-sign-service-tokens";

    private SecretKey key(String secret) {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private Claims parse(String token, String secret) {
        return Jwts.parser().verifyWith(key(secret)).build().parseSignedClaims(token).getPayload();
    }

    @Test
    void issuedToken_namesIssuerAudienceAndScope_andLivesForSixtySeconds() {
        String token = new ServiceTokenProvider(SECRET).issueForHostelService();

        Claims claims = parse(token, SECRET);

        assertEquals("booking-service", claims.getIssuer());
        assertEquals("booking-service", claims.getSubject());
        assertTrue(claims.getAudience().contains("hostel-service"));
        assertEquals("rooms", claims.get("scope", String.class));
        assertNotNull(claims.getId());
        assertEquals(60_000L, claims.getExpiration().getTime() - claims.getIssuedAt().getTime());
    }

    @Test
    void issuedToken_carriesNoUserRole() {
        Claims claims = parse(new ServiceTokenProvider(SECRET).issueForHostelService(), SECRET);

        assertNull(claims.get("role"));
    }

    @Test
    void issuedToken_cannotBeVerifiedWithTheUserSecret() {
        String token = new ServiceTokenProvider(SECRET).issueForHostelService();

        assertThrows(JwtException.class, () -> parse(token, USER_SECRET));
    }

    @Test
    void everyTokenIsDistinct() {
        ServiceTokenProvider provider = new ServiceTokenProvider(SECRET);

        assertNotEquals(provider.issueForHostelService(), provider.issueForHostelService());
    }

    @Test
    void aWeakOrMissingSecretStopsStartup() {
        assertThrows(IllegalStateException.class, () -> new ServiceTokenProvider("too-short"));
        assertThrows(IllegalStateException.class, () -> new ServiceTokenProvider(""));
        assertThrows(IllegalStateException.class, () -> new ServiceTokenProvider(null));
    }
}
