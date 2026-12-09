package com.shreyansh.hostelfinderbackend.security;

import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Only a valid service token may use /internal/**. User tokens of every role are refused, and
 * a service token opens nothing outside /internal/**.
 */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class InternalRoomSecurityIntegrationTest {

    private static final String BODY = "{\"bookingId\": 1, \"attempt\": 1}";
    private static final long MISSING_HOSTEL = 987_654L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private HostelRepository hostelRepository;

    @Autowired
    private UserRepository userRepository;

    @Value("${service-token.secret}")
    private String serviceSecret;

    @Value("${jwt.secret}")
    private String userSecret;

    private String serviceToken(String secret, String issuer, String audience, String scope,
                                Instant issuedAt, Instant expiresAt) {
        var builder = Jwts.builder()
                .issuer(issuer)
                .subject(issuer)
                .audience().add(audience).and()
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt));
        if (scope != null) {
            builder.claim("scope", scope);
        }
        return builder.signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private String validServiceToken() {
        Instant now = Instant.now();
        return serviceToken(serviceSecret, "booking-service", "hostel-service", "rooms", now, now.plusSeconds(60));
    }

    private ResultActions call(String path, String bearerToken) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(BODY);
        if (bearerToken != null) {
            request = request.header("Authorization", "Bearer " + bearerToken);
        }
        return mockMvc.perform(request);
    }

    private static String reservePath(long hostelId) {
        return "/internal/hostels/" + hostelId + "/rooms/reserve";
    }

    private static String releasePath(long hostelId) {
        return "/internal/hostels/" + hostelId + "/rooms/release";
    }

    @Test
    void internalEndpoints_refuseRequestsWithoutAToken() throws Exception {
        call(reservePath(MISSING_HOSTEL), null).andExpect(status().isForbidden());
        call(releasePath(MISSING_HOSTEL), null).andExpect(status().isForbidden());
    }

    @Test
    void internalEndpoints_refuseUserTokensOfEveryRole() throws Exception {
        for (String role : new String[]{"STUDENT", "OWNER", "ADMIN"}) {
            String userToken = jwtService.generateToken("someone@test.com", role);
            call(reservePath(MISSING_HOSTEL), userToken).andExpect(status().isForbidden());
            call(releasePath(MISSING_HOSTEL), userToken).andExpect(status().isForbidden());
        }
    }

    @Test
    void internalEndpoints_refuseAUserTokenThatClaimsToBeAService() throws Exception {
        String forged = jwtService.generateToken("booking-service", "SERVICE");
        call(reservePath(MISSING_HOSTEL), forged).andExpect(status().isForbidden());

        String forgedAdmin = jwtService.generateToken("booking-service", "INTERNAL_SERVICE");
        call(reservePath(MISSING_HOSTEL), forgedAdmin).andExpect(status().isForbidden());
    }

    @Test
    void internalEndpoints_refuseAServiceTokenSignedWithTheUserSecret() throws Exception {
        Instant now = Instant.now();
        String token = serviceToken(userSecret, "booking-service", "hostel-service", "rooms", now, now.plusSeconds(60));

        call(reservePath(MISSING_HOSTEL), token).andExpect(status().isForbidden());
    }

    @Test
    void internalEndpoints_refuseServiceTokensWithTheWrongClaimsOrLifetime() throws Exception {
        Instant now = Instant.now();
        String[] bad = {
                serviceToken(serviceSecret, "someone-else", "hostel-service", "rooms", now, now.plusSeconds(60)),
                serviceToken(serviceSecret, "booking-service", "booking-service", "rooms", now, now.plusSeconds(60)),
                serviceToken(serviceSecret, "booking-service", "hostel-service", "admin", now, now.plusSeconds(60)),
                serviceToken(serviceSecret, "booking-service", "hostel-service", null, now, now.plusSeconds(60)),
                serviceToken(serviceSecret, "booking-service", "hostel-service", "rooms",
                        now.minusSeconds(300), now.minusSeconds(120)),
                serviceToken(serviceSecret, "booking-service", "hostel-service", "rooms",
                        now, now.plus(Duration.ofHours(1)))
        };
        for (String token : bad) {
            call(reservePath(MISSING_HOSTEL), token).andExpect(status().isForbidden());
        }
    }

    @Test
    void aValidServiceToken_getsPastSecurity() throws Exception {
        // No such hostel, so the request is authorized and then answered 404 by the service.
        call(reservePath(MISSING_HOSTEL), validServiceToken()).andExpect(status().isNotFound());
        call(releasePath(MISSING_HOSTEL), validServiceToken()).andExpect(status().isNotFound());
    }

    @Test
    void aValidServiceToken_canReserveAndReleaseARealHostel() throws Exception {
        Hostel hostel = new Hostel();
        hostel.setName("Security Test Hostel");
        hostel.setAddress("Test Address");
        hostel.setCity("Bhopal");
        hostel.setRentPerMonth(5000.0);
        hostel.setGenderPreference(GenderPreference.CO_ED);
        hostel.setContactName("Warden");
        hostel.setContactPhone("9999999999");
        hostel.setTotalRooms(2);
        hostel.setAvailableRooms(2);
        hostel.setOwner(userRepository.findByEmail("owner@test.com").orElseThrow());
        Long id = hostelRepository.save(hostel).getId();

        call(reservePath(id), validServiceToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("RESERVED"));
        call(releasePath(id), validServiceToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("RELEASED"));
    }

    @Test
    void aServiceToken_opensNothingOutsideInternalEndpoints() throws Exception {
        String token = validServiceToken();

        mockMvc.perform(post("/hostels").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/test").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/hostels/my").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void internalEndpoints_validateTheirBody() throws Exception {
        mockMvc.perform(post(reservePath(MISSING_HOSTEL))
                        .header("Authorization", "Bearer " + validServiceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attempt\": 0}"))
                .andExpect(status().isBadRequest());
    }
}
