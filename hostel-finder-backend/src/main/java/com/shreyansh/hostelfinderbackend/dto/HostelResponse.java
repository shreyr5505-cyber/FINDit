package com.shreyansh.hostelfinderbackend.dto;

import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import lombok.Data;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Data
public class HostelResponse {

    private Long id;
    private String name;
    private String description;
    private String address;
    private String city;
    private Double rentPerMonth;
    private GenderPreference genderPreference;
    private List<String> amenities;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private Integer totalRooms;
    private Integer availableRooms;

    // ── Changed ───────────────────────────────────────────────────────────────
    // Was: private String ownerEmail;
    // Now: ownerId + ownerName — exposes only safe owner information.
    // The full User entity is never returned; password and role stay server-side.
    private Long   ownerId;
    private String ownerName;

    public static HostelResponse from(Hostel hostel) {
        HostelResponse response = new HostelResponse();
        response.setId(hostel.getId());
        response.setName(hostel.getName());
        response.setDescription(hostel.getDescription());
        response.setAddress(hostel.getAddress());
        response.setCity(hostel.getCity());
        response.setRentPerMonth(hostel.getRentPerMonth());
        response.setGenderPreference(hostel.getGenderPreference());
        response.setContactName(hostel.getContactName());
        response.setContactPhone(hostel.getContactPhone());
        response.setContactEmail(hostel.getContactEmail());
        response.setTotalRooms(hostel.getTotalRooms());
        response.setAvailableRooms(hostel.getAvailableRooms());

        // ── Changed ───────────────────────────────────────────────────────────
        // Was: response.setOwnerEmail(hostel.getOwnerEmail());
        // Now: navigate the @ManyToOne to read id and name from the User entity.
        // Safe because from() is always called inside a @Transactional method,
        // keeping the Hibernate session open for lazy proxy resolution.
        response.setOwnerId(hostel.getOwner().getId());
        response.setOwnerName(hostel.getOwner().getFullName());

        if (hostel.getAmenities() != null && !hostel.getAmenities().isBlank()) {
            response.setAmenities(Arrays.asList(hostel.getAmenities().split(",")));
        } else {
            response.setAmenities(Collections.emptyList());
        }

        return response;
    }
}