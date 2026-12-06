package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.dto.LoginRequest;
import com.shreyansh.hostelfinderbackend.dto.LoginResponse;
import com.shreyansh.hostelfinderbackend.dto.RegisterRequest;
import com.shreyansh.hostelfinderbackend.entity.Role;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import com.shreyansh.hostelfinderbackend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private UserService userService;

    @Test
    void registerUser_shouldRegisterSuccessfully() {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("test@example.com");
        request.setPassword("password123");
        request.setRole(Role.STUDENT);

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode("password123"))
                .thenReturn("hashedPassword");

        User savedUser = new User(
                1L,
                "Test User",
                "test@example.com",
                "hashedPassword",
                Role.STUDENT
        );

        when(userRepository.save(any(User.class)))
                .thenReturn(savedUser);

        User result = userService.registerUser(request);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("test@example.com", result.getEmail());
        assertEquals("hashedPassword", result.getPassword());
        assertEquals(Role.STUDENT, result.getRole());

        verify(passwordEncoder).encode("password123");
        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerUser_shouldRejectDuplicateEmail() {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("test@example.com");
        request.setPassword("password123");
        request.setRole(Role.STUDENT);

        User existingUser = new User(
                1L,
                "Existing User",
                "test@example.com",
                "hashedPassword",
                Role.STUDENT
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(existingUser));

        assertThrows(
                BadRequestException.class,
                () -> userService.registerUser(request)
        );

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void loginUser_shouldLoginSuccessfully() {

        LoginRequest request = new LoginRequest();
        request.setEmail("test@example.com");
        request.setPassword("password123");

        User user = new User(
                1L,
                "Test User",
                "test@example.com",
                "hashedPassword",
                Role.STUDENT
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("password123", "hashedPassword"))
                .thenReturn(true);

        when(jwtService.generateToken(
                "test@example.com",
                "STUDENT"
        )).thenReturn("jwt-token");

        LoginResponse result = userService.loginUser(request);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("Test User", result.getFullName());
        assertEquals("test@example.com", result.getEmail());
        assertEquals(Role.STUDENT, result.getRole());
        assertEquals("jwt-token", result.getToken());
    }

    @Test
    void loginUser_shouldRejectUnknownEmail() {

        LoginRequest request = new LoginRequest();
        request.setEmail("unknown@example.com");
        request.setPassword("password123");

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> userService.loginUser(request)
        );

        verify(passwordEncoder, never())
                .matches(anyString(), anyString());

        verify(jwtService, never())
                .generateToken(anyString(), anyString());
    }

    @Test
    void loginUser_shouldRejectIncorrectPassword() {

        LoginRequest request = new LoginRequest();
        request.setEmail("test@example.com");
        request.setPassword("wrongPassword");

        User user = new User(
                1L,
                "Test User",
                "test@example.com",
                "hashedPassword",
                Role.STUDENT
        );

        when(userRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "wrongPassword",
                "hashedPassword"
        )).thenReturn(false);

        assertThrows(
                BadRequestException.class,
                () -> userService.loginUser(request)
        );

        verify(jwtService, never())
                .generateToken(anyString(), anyString());
    }

    @Test
    void registerUser_shouldRejectAdminRole() {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Sneaky Admin");
        request.setEmail("sneaky@example.com");
        request.setPassword("password123");
        request.setRole(Role.ADMIN);

        assertThrows(
                BadRequestException.class,
                () -> userService.registerUser(request)
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(passwordEncoder);
    }
}
