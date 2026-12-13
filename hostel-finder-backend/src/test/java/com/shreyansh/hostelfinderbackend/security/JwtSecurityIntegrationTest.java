package com.shreyansh.hostelfinderbackend.security;

import org.springframework.test.context.ActiveProfiles;
import com.shreyansh.hostelfinderbackend.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.util.AssertionErrors.assertNotNull;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class JwtSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    // ---------------------------------------------------------
    // OWNER
    // ---------------------------------------------------------

    @Test
    void ownerToken_shouldAllowCreateHostel() throws Exception {

        String token = jwtService.generateToken(
                "owner@test.com",
                Role.OWNER.name()
        );

        mockMvc.perform(
                        post("/hostels")
                                .header("Authorization", "Bearer " + token)
                                .contentType("application/json")
                                .content("""
                                {
                                    "name": "Security Test Hostel",
                                    "description": "Testing owner authorization",
                                    "address": "MP Nagar, Bhopal",
                                    "city": "Bhopal",
                                    "rentPerMonth": 8000,
                                    "genderPreference": "CO_ED",
                                    "amenities": ["WiFi"],
                                    "contactName": "Test Owner",
                                    "contactPhone": "9876543210",
                                    "contactEmail": "owner@test.com",
                                    "totalRooms": 10,
                                    "availableRooms": 5
                                }
                                """)
                )
                .andExpect(status().isCreated());
    }

    @Test
    void studentToken_shouldNotAllowCreateHostel() throws Exception {

        String token = jwtService.generateToken(
                "shreyansh.student@gmail.com",
                Role.STUDENT.name()
        );

        mockMvc.perform(
                        post("/hostels")
                                .header("Authorization", "Bearer " + token)
                                .contentType("application/json")
                                .content("""
                                {
                                    "name": "Unauthorized Hostel",
                                    "address": "Bhopal",
                                    "city": "Bhopal",
                                    "rentPerMonth": 7000,
                                    "genderPreference": "CO_ED",
                                    "contactName": "Student",
                                    "contactPhone": "9876543210",
                                    "totalRooms": 10,
                                    "availableRooms": 5
                                }
                                """)
                )
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------
    // ADMIN
    // ---------------------------------------------------------

    @Test
    void adminToken_shouldAllowAdminEndpoint() throws Exception {

        String token = jwtService.generateToken(
                "admin@test.com",
                Role.ADMIN.name()
        );

        mockMvc.perform(
                        get("/admin/test")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk())
                .andExpect(
                        content().string(
                                "Admin access confirmed. Welcome."
                        )
                );
    }

    @Test
    void studentToken_shouldNotAllowAdminEndpoint() throws Exception {

        String token = jwtService.generateToken(
                "shreyansh.student@gmail.com",
                Role.STUDENT.name()
        );

        mockMvc.perform(
                        get("/admin/test")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------
    // AUTHENTICATED USER
    // ---------------------------------------------------------

    @Test
    void studentToken_shouldAllowCreateReview() throws Exception {

        String ownerToken = jwtService.generateToken(
                "owner@test.com",
                Role.OWNER.name()
        );

        String studentToken = jwtService.generateToken(
                "shreyansh.student@gmail.com",
                Role.STUDENT.name()
        );

        // Create a fresh hostel specifically for this test
        MvcResult hostelResult = mockMvc.perform(
                        post("/hostels")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType("application/json")
                                .content("""
                                {
                                    "name": "Review Test Hostel",
                                    "description": "Hostel created for review integration test",
                                    "address": "MP Nagar, Bhopal",
                                    "city": "Bhopal",
                                    "rentPerMonth": 7500,
                                    "genderPreference": "CO_ED",
                                    "amenities": ["WiFi"],
                                    "contactName": "Test Owner",
                                    "contactPhone": "9876543210",
                                    "contactEmail": "owner@test.com",
                                    "totalRooms": 10,
                                    "availableRooms": 5
                                }
                                """)
                )
                .andExpect(status().isCreated())
                .andReturn();

        String response = hostelResult.getResponse().getContentAsString();

        Integer hostelIdValue = com.jayway.jsonpath.JsonPath.read(
                response,
                "$.id"
        );

        Long hostelId = hostelIdValue.longValue();

        assertNotNull("Hostel ID should not be null", hostelId);

        // Student reviews the freshly created hostel
        mockMvc.perform(
                        post("/hostels/" + hostelId + "/reviews")
                                .header("Authorization", "Bearer " + studentToken)
                                .contentType("application/json")
                                .content("""
                                {
                                    "rating": 5,
                                    "comment": "Security integration test review"
                                }
                                """)
                )
                .andExpect(status().isCreated());
    }

    @Test
    void studentToken_shouldAllowAddFavorite() throws Exception {

        String ownerToken = jwtService.generateToken(
                "owner@test.com",
                Role.OWNER.name()
        );

        String studentToken = jwtService.generateToken(
                "shreyansh.student@gmail.com",
                Role.STUDENT.name()
        );

        // Create a fresh hostel specifically for this test
        MvcResult hostelResult = mockMvc.perform(
                        post("/hostels")
                                .header("Authorization", "Bearer " + ownerToken)
                                .contentType("application/json")
                                .content("""
                                {
                                    "name": "Favorite Test Hostel",
                                    "description": "Hostel created for favorite integration test",
                                    "address": "MP Nagar, Bhopal",
                                    "city": "Bhopal",
                                    "rentPerMonth": 7500,
                                    "genderPreference": "CO_ED",
                                    "amenities": ["WiFi"],
                                    "contactName": "Test Owner",
                                    "contactPhone": "9876543210",
                                    "contactEmail": "owner@test.com",
                                    "totalRooms": 10,
                                    "availableRooms": 5
                                }
                                """)
                )
                .andExpect(status().isCreated())
                .andReturn();

        String response = hostelResult.getResponse().getContentAsString();

        Integer hostelIdValue = com.jayway.jsonpath.JsonPath.read(
                response,
                "$.id"
        );

        Long hostelId = hostelIdValue.longValue();
        assertNotNull("Hostel ID should not be null", hostelId);

        // Student favorites the freshly created hostel
        mockMvc.perform(
                        post("/hostels/" + hostelId + "/favorite")
                                .header("Authorization", "Bearer " + studentToken)
                )
                .andExpect(status().isCreated());
    }

    // ---------------------------------------------------------
    // INVALID JWT
    // ---------------------------------------------------------

    @Test
    void invalidToken_shouldReturn403() throws Exception {

        mockMvc.perform(
                        get("/users/me/favorites")
                                .header(
                                        "Authorization",
                                        "Bearer this-is-not-a-valid-jwt"
                                )
                )
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------
    // PUBLIC ENDPOINT WITH JWT
    // ---------------------------------------------------------

    @Test
    void publicHostelEndpoint_shouldRemainAccessibleWithStudentToken()
            throws Exception {

        String token = jwtService.generateToken(
                "shreyansh.student@gmail.com",
                Role.STUDENT.name()
        );

        mockMvc.perform(
                        get("/hostels")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk());
    }
}