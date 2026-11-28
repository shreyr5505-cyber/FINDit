package com.shreyansh.hostelfinderbackend.dto;

import com.shreyansh.hostelfinderbackend.entity.Role;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class LoginResponse {
    private Long id;
    private String fullName;
    private String email;
    private Role role;
    private String token;
}