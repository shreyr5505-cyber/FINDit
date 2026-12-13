package com.shreyansh.bookingservice;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;

/**
 * Builds tokens exactly the way the Hostel Service does (subject = e-mail, claim "role", HMAC key
 * from the UTF-8 bytes of the secret), so these tests prove compatibility with real user tokens.
 */
public final class TestTokens {

    private TestTokens() {
    }

    public static String token(String secret, String email, String role, Duration validFor) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(new Date(now - 60_000))
                .expiration(new Date(now + validFor.toMillis()))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    public static String tokenWithoutRole(String secret, String email) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3_600_000))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    public static String tokenWithoutSubject(String secret, String role) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claim("role", role)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3_600_000))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
