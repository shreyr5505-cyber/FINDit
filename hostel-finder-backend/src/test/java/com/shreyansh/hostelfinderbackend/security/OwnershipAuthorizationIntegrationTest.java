package com.shreyansh.hostelfinderbackend.security;

import org.springframework.test.context.ActiveProfiles;
import com.shreyansh.hostelfinderbackend.entity.Role;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class OwnershipAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setup() {
        if (userRepository.findByEmail("owner2@test.com").isEmpty()) {
            User owner2 = new User();
            owner2.setFullName("Owner Two");
            owner2.setEmail("owner2@test.com");
            owner2.setPassword(passwordEncoder.encode("password123"));
            owner2.setRole(Role.OWNER);

            userRepository.save(owner2);
        }
    }

    private String ownerToken() {
        return jwtService.generateToken(
                "owner@test.com",
                "OWNER"
        );
    }

    private String owner2Token() {
        return jwtService.generateToken(
                "owner2@test.com",
                "OWNER"
        );
    }

    private Long createHostel(String token) throws Exception {

        String response = mockMvc.perform(
                        post("/hostels")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "name": "Ownership Test Hostel",
                                    "description": "Test hostel",
                                    "address": "Test Address",
                                    "city": "Bhopal",
                                    "rentPerMonth": 7000,
                                    "genderPreference": "CO_ED",
                                    "amenities": ["WiFi", "Mess"],
                                    "contactName": "Test Owner",
                                    "contactPhone": "9876543210",
                                    "contactEmail": "owner@test.com",
                                    "totalRooms": 20,
                                    "availableRooms": 10
                                }
                                """)
                ).andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Extract hostel ID from response JSON
        String id = response.replaceAll("(?s).*\"id\"\\s*:\\s*(\\d+).*", "$1");

        return Long.parseLong(id);
    }

    @Test
    void ownerCanUpdateOwnHostel() throws Exception {

        Long hostelId = createHostel(ownerToken());

        mockMvc.perform(
                put("/hostels/" + hostelId)
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Updated Hostel",
                                    "description": "Updated description",
                                    "address": "Updated Address",
                                    "city": "Bhopal",
                                    "rentPerMonth": 7500,
                                    "genderPreference": "CO_ED",
                                    "amenities": ["WiFi", "Mess", "Parking"],
                                    "contactName": "Test Owner",
                                    "contactPhone": "9876543210",
                                    "contactEmail": "owner@test.com",
                                    "totalRooms": 20,
                                    "availableRooms": 8
                                }
                                """)
        ).andExpect(status().isOk());
    }

    @Test
    void ownerCannotUpdateAnotherOwnersHostel() throws Exception {

        Long hostelId = createHostel(ownerToken());

        mockMvc.perform(
                put("/hostels/" + hostelId)
                        .header("Authorization", "Bearer " + owner2Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Hacked Hostel",
                                    "description": "Should not work",
                                    "address": "Fake Address",
                                    "city": "Bhopal",
                                    "rentPerMonth": 1000,
                                    "genderPreference": "CO_ED",
                                    "amenities": ["WiFi"],
                                    "contactName": "Owner Two",
                                    "contactPhone": "9999999999",
                                    "contactEmail": "owner2@test.com",
                                    "totalRooms": 10,
                                    "availableRooms": 5
                                }
                                """)
        ).andExpect(status().isBadRequest());
    }

    @Test
    void ownerCanDeleteOwnHostel() throws Exception {

        Long hostelId = createHostel(ownerToken());

        mockMvc.perform(
                delete("/hostels/" + hostelId)
                        .header("Authorization", "Bearer " + ownerToken())
        ).andExpect(status().isNoContent());
    }

    @Test
    void ownerCannotDeleteAnotherOwnersHostel() throws Exception {

        Long hostelId = createHostel(ownerToken());

        mockMvc.perform(
                delete("/hostels/" + hostelId)
                        .header("Authorization", "Bearer " + owner2Token())
        ).andExpect(status().isBadRequest());
    }
}