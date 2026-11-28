package com.shreyansh.hostelfinderbackend.dto;

import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.util.List;

@Data
public class HostelRequest {
    @NotBlank(message = "Hostel name is required")
    private String name;

    // Optional — no validation
    private String description;

    @NotBlank(message = "Address is required")
    private String address;

    @NotBlank(message = "City is required")
    private String city;

    @NotNull(message = "Rent per month is required")
    @Positive(message = "Rent must be a positive value")
    private Double rentPerMonth;

    @NotNull(message = "Gender preference is required")
    private GenderPreference genderPreference;

    // Optional — no validation
    private List<String> amenities;

    @NotBlank(message = "Contact name is required")
    private String contactName;

    @NotBlank(message = "Contact phone is required")
    private String contactPhone;

    // Optional — no validation
    private String contactEmail;

    @NotNull(message = "Total rooms is required")
    @Positive(message = "Total rooms must be a positive number")
    private Integer totalRooms;

    @NotNull(message = "Available rooms is required")
    @PositiveOrZero(message = "Available rooms cannot be negative")
    private Integer availableRooms;


}