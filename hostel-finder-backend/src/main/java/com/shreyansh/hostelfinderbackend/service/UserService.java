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
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public User registerUser(RegisterRequest request) {
        // ADMIN accounts are never created through public registration.
        if (request.getRole() == Role.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be created through registration.");
        }

        boolean emailExists = userRepository.findByEmail(request.getEmail()).isPresent();

        if (emailExists) {
            throw new BadRequestException("Email already registered: " + request.getEmail());
        }

        User user = new User();
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        user.setRole(request.getRole());

        return userRepository.save(user);
    }


    public LoginResponse loginUser(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("No account found with email: " + request.getEmail()));

        boolean passwordMatches = passwordEncoder.matches(request.getPassword(), user.getPassword());
        if (!passwordMatches) {
            throw new BadRequestException("Incorrect password.");
        }

        String token = jwtService.generateToken(
                user.getEmail(),
                user.getRole().name()
        );

        return new LoginResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                token
        );
    }
}