package com.shreyansh.bookingservice.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Issues the short-lived token this service sends to the Hostel Service's /internal endpoints.
 *
 * Signed with SERVICE_TOKEN_SECRET, which is deliberately different from the user-token secret,
 * so a user token can never be used as a service token or the other way round. The token names
 * its issuer, its audience and a scope, carries no user role, and expires after 60 seconds.
 */
@Component
public class ServiceTokenProvider {

    static final String ISSUER = "booking-service";
    static final String AUDIENCE = "hostel-service";
    static final String SCOPE = "rooms";
    static final int MIN_SECRET_BYTES = 32;
    static final Duration LIFETIME = Duration.ofSeconds(60);

    private final SecretKey key;

    public ServiceTokenProvider(@Value("${service-token.secret}") String secret) {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "service-token.secret must be at least " + MIN_SECRET_BYTES
                            + " bytes. Set SERVICE_TOKEN_SECRET (it must match the Hostel Service and differ from JWT_SECRET).");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String issueForHostelService() {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(ISSUER)
                .audience().add(AUDIENCE).and()
                .claim("scope", SCOPE)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(LIFETIME)))
                .signWith(key)
                .compact();
    }
}
