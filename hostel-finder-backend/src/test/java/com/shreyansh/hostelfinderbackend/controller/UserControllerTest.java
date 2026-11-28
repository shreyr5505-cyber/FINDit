package com.shreyansh.hostelfinderbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreyansh.hostelfinderbackend.dto.LoginResponse;
import com.shreyansh.hostelfinderbackend.dto.RegisterRequest;
import com.shreyansh.hostelfinderbackend.entity.Role;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.security.JwtService;
import com.shreyansh.hostelfinderbackend.service.UserService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@DisplayName("UserController Tests")
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();


    // ─────────────────────────────────────────────────────────────
    // Registration
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /users/register: valid request returns 200")
    void register_validRequest_returns200() throws Exception {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("student@test.com");
        request.setPassword("pass123");
        request.setRole(Role.STUDENT);

        User savedUser = new User(
                1L,
                "Test User",
                "student@test.com",
                "hashedPassword",
                Role.STUDENT
        );

        when(userService.registerUser(any(RegisterRequest.class)))
                .thenReturn(savedUser);

        mockMvc.perform(
                        post("/users/register")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Test User"))
                .andExpect(jsonPath("$.email").value("student@test.com"))
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }


    @Test
    @DisplayName("POST /users/register: blank fullName returns 400")
    void register_blankFullName_returns400() throws Exception {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("");
        request.setEmail("student@test.com");
        request.setPassword("pass123");
        request.setRole(Role.STUDENT);

        mockMvc.perform(
                        post("/users/register")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());
    }


    @Test
    @DisplayName("POST /users/register: invalid email returns 400")
    void register_invalidEmail_returns400() throws Exception {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("not-an-email");
        request.setPassword("pass123");
        request.setRole(Role.STUDENT);

        mockMvc.perform(
                        post("/users/register")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());
    }


    @Test
    @DisplayName("POST /users/register: short password returns 400")
    void register_shortPassword_returns400() throws Exception {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("student@test.com");
        request.setPassword("ab");
        request.setRole(Role.STUDENT);

        mockMvc.perform(
                        post("/users/register")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());
    }


    @Test
    @DisplayName("POST /users/register: missing role returns 400")
    void register_missingRole_returns400() throws Exception {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("student@test.com");
        request.setPassword("pass123");
        request.setRole(null);

        mockMvc.perform(
                        post("/users/register")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());
    }


    @Test
    @DisplayName("POST /users/register: duplicate email returns 400")
    void register_duplicateEmail_returns400() throws Exception {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("student@test.com");
        request.setPassword("pass123");
        request.setRole(Role.STUDENT);

        when(userService.registerUser(any(RegisterRequest.class)))
                .thenThrow(
                        new BadRequestException(
                                "Email already registered: " + request.getEmail()
                        )
                );

        mockMvc.perform(
                        post("/users/register")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.message")
                                .value("Email already registered: student@test.com")
                );
    }


    // ─────────────────────────────────────────────────────────────
    // Login
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /users/login: valid credentials return 200 with token")
    void login_validCredentials_returns200WithToken() throws Exception {

        LoginResponse response = new LoginResponse(
                1L,
                "Test User",
                "student@test.com",
                Role.STUDENT,
                "mock.jwt.token"
        );

        when(userService.loginUser(any()))
                .thenReturn(response);

        String request =
                """
                {
                    "email": "student@test.com",
                    "password": "pass123"
                }
                """;

        mockMvc.perform(
                        post("/users/login")
                                .contentType("application/json")
                                .content(request)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("mock.jwt.token"))
                .andExpect(jsonPath("$.email").value("student@test.com"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }


    @Test
    @DisplayName("POST /users/login: unknown email returns 404")
    void login_unknownEmail_returns404() throws Exception {

        when(userService.loginUser(any()))
                .thenThrow(
                        new ResourceNotFoundException(
                                "No account found with email: ghost@test.com"
                        )
                );

        String request =
                """
                {
                    "email": "ghost@test.com",
                    "password": "pass123"
                }
                """;

        mockMvc.perform(
                        post("/users/login")
                                .contentType("application/json")
                                .content(request)
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(
                        jsonPath("$.message")
                                .value("No account found with email: ghost@test.com")
                );
    }


    @Test
    @DisplayName("POST /users/login: wrong password returns 400")
    void login_wrongPassword_returns400() throws Exception {

        when(userService.loginUser(any()))
                .thenThrow(
                        new BadRequestException("Incorrect password.")
                );

        String request =
                """
                {
                    "email": "student@test.com",
                    "password": "wrong"
                }
                """;

        mockMvc.perform(
                        post("/users/login")
                                .contentType("application/json")
                                .content(request)
                )
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.message").value("Incorrect password.")
                );
    }


    @Test
    @DisplayName("POST /users/login: invalid email returns 400")
    void login_invalidEmail_returns400() throws Exception {

        String request =
                """
                {
                    "email": "bademail",
                    "password": "pass123"
                }
                """;

        mockMvc.perform(
                        post("/users/login")
                                .contentType("application/json")
                                .content(request)
                )
                .andExpect(status().isBadRequest());
    }
}