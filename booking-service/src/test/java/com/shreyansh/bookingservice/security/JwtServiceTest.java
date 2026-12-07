package com.shreyansh.bookingservice.security;

import com.shreyansh.bookingservice.TestTokens;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-comfortably-longer-than-32-bytes";
    private static final String OTHER_SECRET = "a-completely-different-secret-also-longer-than-32-bytes";

    private final JwtService jwtService = new JwtService(SECRET);

    @Test
    void parse_acceptsTokenBuiltLikeTheHostelService() {
        String token = TestTokens.token(SECRET, "student@example.com", "STUDENT", Duration.ofHours(1));

        var claims = jwtService.parse(token);

        assertTrue(claims.isPresent());
        assertEquals("student@example.com", claims.get().email());
        assertEquals("STUDENT", claims.get().role());
    }

    @Test
    void parse_acceptsAllThreeRoles() {
        for (String role : new String[]{"STUDENT", "OWNER", "ADMIN"}) {
            var claims = jwtService.parse(TestTokens.token(SECRET, "u@example.com", role, Duration.ofHours(1)));
            assertTrue(claims.isPresent(), role);
            assertEquals(role, claims.get().role());
        }
    }

    @Test
    void parse_rejectsTokenSignedWithAnotherSecret() {
        String token = TestTokens.token(OTHER_SECRET, "student@example.com", "STUDENT", Duration.ofHours(1));
        assertTrue(jwtService.parse(token).isEmpty());
    }

    @Test
    void parse_rejectsExpiredToken() {
        String token = TestTokens.token(SECRET, "student@example.com", "STUDENT", Duration.ofHours(-1));
        assertTrue(jwtService.parse(token).isEmpty());
    }

    @Test
    void parse_rejectsTamperedToken() {
        String token = TestTokens.token(SECRET, "student@example.com", "STUDENT", Duration.ofHours(1));
        String[] parts = token.split("\\.");
        String payload = parts[1];
        char swapped = payload.charAt(5) == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + payload.substring(0, 5) + swapped + payload.substring(6) + "." + parts[2];

        assertTrue(jwtService.parse(tampered).isEmpty());
    }

    @Test
    void parse_rejectsGarbageAndBlank() {
        assertTrue(jwtService.parse("not-a-jwt").isEmpty());
        assertTrue(jwtService.parse("").isEmpty());
        assertTrue(jwtService.parse("a.b.c").isEmpty());
    }

    @Test
    void parse_rejectsUnknownRolesSoOtherTokenKindsNeverAuthenticate() {
        assertTrue(jwtService.parse(
                TestTokens.token(SECRET, "svc@example.com", "SERVICE", Duration.ofHours(1))).isEmpty());
        assertTrue(jwtService.parse(
                TestTokens.token(SECRET, "x@example.com", "SUPERUSER", Duration.ofHours(1))).isEmpty());
    }

    @Test
    void parse_rejectsTokenWithoutRoleOrSubject() {
        assertTrue(jwtService.parse(TestTokens.tokenWithoutRole(SECRET, "student@example.com")).isEmpty());
        assertTrue(jwtService.parse(TestTokens.tokenWithoutSubject(SECRET, "STUDENT")).isEmpty());
    }

    @Test
    void constructor_failsFastOnWeakOrMissingSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short"));
        assertThrows(IllegalStateException.class, () -> new JwtService(""));
        assertThrows(IllegalStateException.class, () -> new JwtService(null));
    }
}
