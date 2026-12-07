package com.shreyansh.hostelfinderbackend.security;

import org.springframework.test.context.ActiveProfiles;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class AuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private String uniqueEmail() {
        return "auth_" + UUID.randomUUID() + "@test.com";
    }

    @Test
    void userCanRegister() throws Exception {

        String email = uniqueEmail();

        mockMvc.perform(
                        post("/users/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "fullName": "Authentication Test User",
                                    "email": "%s",
                                    "password": "password123",
                                    "role": "STUDENT"
                                }
                                """.formatted(email))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Authentication Test User"))
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void registeredUserCanLoginAndReceiveJwt() throws Exception {

        String email = uniqueEmail();

        // Registration -> 201 Created
        mockMvc.perform(
                        post("/users/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "fullName": "Login Test User",
                                    "email": "%s",
                                    "password": "password123",
                                    "role": "STUDENT"
                                }
                                """.formatted(email))
                )
                .andExpect(status().isCreated());

        // Login -> 200 OK
        mockMvc.perform(
                        post("/users/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "email": "%s",
                                    "password": "password123"
                                }
                                """.formatted(email))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void loginWithWrongPasswordShouldReturn400() throws Exception {

        String email = uniqueEmail();

        mockMvc.perform(
                        post("/users/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "fullName": "Wrong Password Test",
                                    "email": "%s",
                                    "password": "password123",
                                    "role": "STUDENT"
                                }
                                """.formatted(email))
                )
                .andExpect(status().isCreated());

        mockMvc.perform(
                        post("/users/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "email": "%s",
                                    "password": "wrongpassword"
                                }
                                """.formatted(email))
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void jwtFromLoginShouldAccessProtectedEndpoint() throws Exception {

        String email = uniqueEmail();

        mockMvc.perform(
                        post("/users/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "fullName": "JWT Flow Test",
                                    "email": "%s",
                                    "password": "password123",
                                    "role": "STUDENT"
                                }
                                """.formatted(email))
                )
                .andExpect(status().isCreated());

        String loginResponse = mockMvc.perform(
                        post("/users/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "email": "%s",
                                    "password": "password123"
                                }
                                """.formatted(email))
                )
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = loginResponse
                .replaceAll(
                        "(?s).*\"token\"\\s*:\\s*\"([^\"]+)\".*",
                        "$1"
                );

        mockMvc.perform(
                        get("/users/me/favorites")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk());
    }

    @Test
    void invalidJwtShouldReturn403() throws Exception {

        mockMvc.perform(
                        get("/users/me/favorites")
                                .header(
                                        "Authorization",
                                        "Bearer definitely.invalid.jwt"
                                )
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void registrationAsAdminShouldReturn400() throws Exception {

        mockMvc.perform(
                        post("/users/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {
                                    "fullName": "Self Made Admin",
                                    "email": "%s",
                                    "password": "password123",
                                    "role": "ADMIN"
                                }
                                """.formatted(uniqueEmail()))
                )
                .andExpect(status().isBadRequest());
    }
}
