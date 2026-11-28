package com.shreyansh.hostelfinderbackend.controller;

import com.shreyansh.hostelfinderbackend.dto.LoginRequest;
import com.shreyansh.hostelfinderbackend.dto.LoginResponse;
import com.shreyansh.hostelfinderbackend.dto.RegisterRequest;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.shreyansh.hostelfinderbackend.dto.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        User savedUser = userService.registerUser(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(UserResponse.from(savedUser));
    }
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = userService.loginUser(request);
        return ResponseEntity.ok(response);
    }
}
