package com.shreyansh.bookingservice.config;

import com.shreyansh.bookingservice.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
/**
 * Browser pre-flight and cross-origin behavior. The test profile uses the default allowed origin,
 * http://localhost:5173.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorsConfigTest {

    private static final String ALLOWED_ORIGIN = "http://localhost:5173";

    @Autowired
    private MockMvc mockMvc;

    @Value("${jwt.secret}")
    private String jwtSecret;

    private ResultActions preflight(String path, String origin, String method, String headers) throws Exception {
        var request = options(path)
                .header("Origin", origin)
                .header("Access-Control-Request-Method", method);
        if (headers != null) {
            request = request.header("Access-Control-Request-Headers", headers);
        }
        return mockMvc.perform(request);
    }

    private String bearer(String email, String role) {
        return "Bearer " + TestTokens.token(jwtSecret, email, role, Duration.ofHours(1));
    }

    // ── pre-flight requests the frontend makes ────────────────────────────────

    @Test
    void preflightForCreatingABooking_isAllowedWithoutAToken() throws Exception {
        preflight("/bookings", ALLOWED_ORIGIN, "POST", "authorization,content-type")
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Methods", containsString("POST")))
                .andExpect(header().string("Access-Control-Allow-Headers", containsStringIgnoringCase("authorization")))
                .andExpect(header().string("Access-Control-Allow-Headers", containsStringIgnoringCase("content-type")));
    }

    @Test
    void preflightForPatchEndpoints_isAllowed() throws Exception {
        for (String path : new String[]{"/bookings/7/cancel", "/owner/bookings/7/accept", "/owner/bookings/7/reject"}) {
            preflight(path, ALLOWED_ORIGIN, "PATCH", "authorization,content-type")
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN))
                    .andExpect(header().string("Access-Control-Allow-Methods", containsString("PATCH")));
        }
    }

    @Test
    void preflightForReads_isAllowed() throws Exception {
        for (String path : new String[]{"/bookings/my", "/owner/bookings"}) {
            preflight(path, ALLOWED_ORIGIN, "GET", "authorization")
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
        }
    }

    @Test
    void credentialsAreNotEnabled() throws Exception {
        preflight("/bookings", ALLOWED_ORIGIN, "POST", "authorization")
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
    }

    // ── what is refused ───────────────────────────────────────────────────────

    @Test
    void preflightFromAnotherOrigin_isRefused() throws Exception {
        preflight("/bookings", "http://evil.example.com", "POST", "authorization")
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void preflightForAMethodThatIsNotAllowed_isRefused() throws Exception {
        for (String method : new String[]{"DELETE", "PUT"}) {
            preflight("/bookings/7", ALLOWED_ORIGIN, method, "authorization")
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void preflightForAHeaderThatIsNotAllowed_isRefused() throws Exception {
        preflight("/bookings", ALLOWED_ORIGIN, "POST", "authorization,x-custom-header")
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Headers",
                        containsStringIgnoringCase("authorization")))
                .andExpect(header().string("Access-Control-Allow-Headers",
                        org.hamcrest.Matchers.not(containsStringIgnoringCase("x-custom-header"))));
    }
    // ── actual requests: CORS must not loosen authorization ───────────────────

    @Test
    void aCrossOriginRequestStillNeedsAToken() throws Exception {
        mockMvc.perform(get("/bookings/my").header("Origin", ALLOWED_ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
    }

    @Test
    void aCrossOriginRequestStillNeedsTheRightRole() throws Exception {
        mockMvc.perform(get("/owner/bookings")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Authorization", bearer("student@example.com", "STUDENT")))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
    }

    @Test
    void aCrossOriginRequestFromAnotherOriginIsRefused() throws Exception {
        mockMvc.perform(get("/health").header("Origin", "http://evil.example.com"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void healthStaysPublicForCrossOriginReads() throws Exception {
        mockMvc.perform(get("/health").header("Origin", ALLOWED_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN));
    }

    // ── configuration parsing ─────────────────────────────────────────────────

    private CorsConfiguration configurationFor(String allowedOrigins) {
        UrlBasedCorsConfigurationSource source =
                (UrlBasedCorsConfigurationSource) new CorsConfig().corsConfigurationSource(allowedOrigins);
        return source.getCorsConfigurations().get("/**");
    }

    @Test
    void severalOriginsCanBeConfigured_andSpacesAndBlanksAreIgnored() {
        CorsConfiguration configuration =
                configurationFor(" http://localhost:5173 , https://findit.example.com ,, ");

        assertEquals(List.of("http://localhost:5173", "https://findit.example.com"), configuration.getAllowedOrigins());
    }

    @Test
    void theConfigurationNeverUsesAWildcardOrCredentials() {
        CorsConfiguration configuration = configurationFor("http://localhost:5173");

        assertFalse(configuration.getAllowedOrigins().contains("*"));
        assertEquals(List.of("GET", "POST", "PATCH", "OPTIONS"), configuration.getAllowedMethods());
        assertEquals(List.of("Authorization", "Content-Type"), configuration.getAllowedHeaders());
        assertFalse(Boolean.TRUE.equals(configuration.getAllowCredentials()));
    }

    @Test
    void anEmptyOriginList_allowsNoBrowserOriginAtAll() {
        assertEquals(List.of(), configurationFor("   ").getAllowedOrigins());
    }
}
