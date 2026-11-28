package com.shreyansh.hostelfinderbackend.controller;

import com.shreyansh.hostelfinderbackend.dto.HostelRequest;
import com.shreyansh.hostelfinderbackend.dto.HostelResponse;
import com.shreyansh.hostelfinderbackend.dto.PagedResponse;

import com.shreyansh.hostelfinderbackend.entity.GenderPreference;

import com.shreyansh.hostelfinderbackend.service.HostelService;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/hostels")
@RequiredArgsConstructor
public class HostelController {

    private final HostelService hostelService;

    // POST /hostels — owner creates a listing
    @PostMapping
    public ResponseEntity<HostelResponse> createHostel(
             @Valid @RequestBody HostelRequest request,
            @AuthenticationPrincipal String ownerEmail) {

        HostelResponse response = hostelService.createHostel(request, ownerEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    @GetMapping
    public ResponseEntity<PagedResponse<HostelResponse>> getAllHostels(
            @RequestParam(required = false)                          String city,
            @RequestParam(required = false)                          Double minRent,
            @RequestParam(required = false)                          Double maxRent,
            @RequestParam(required = false)                          GenderPreference genderPreference,
            // Pagination
            @RequestParam(required = false, defaultValue = "0")      int page,
            @RequestParam(required = false, defaultValue = "10")     int size,
            // Sorting
            @RequestParam(required = false, defaultValue = "id")     String sortBy,
            @RequestParam(required = false, defaultValue = "asc")    String sortDir) {

        return ResponseEntity.ok(
                hostelService.searchHostels(
                        city, minRent, maxRent, genderPreference,
                        page, size, sortBy, sortDir));


    }




    // GET /hostels/{id} — anyone can view a single hostel
    @GetMapping("/{id}")
    public ResponseEntity<HostelResponse> getHostelById(@PathVariable Long id) {
        return ResponseEntity.ok(hostelService.getHostelById(id));
    }

    // GET /hostels/my — logged-in owner sees only their listings
    @GetMapping("/my")
    public ResponseEntity<List<HostelResponse>> getMyHostels(
            @AuthenticationPrincipal String ownerEmail) {

        return ResponseEntity.ok(hostelService.getMyHostels(ownerEmail));
    }

    // PUT /hostels/{id} — owner updates their listing
    @PutMapping("/{id}")
    public ResponseEntity<HostelResponse> updateHostel(
            @PathVariable Long id,
             @ Valid @RequestBody HostelRequest request,
            @AuthenticationPrincipal String ownerEmail) {

        return ResponseEntity.ok(hostelService.updateHostel(id, request, ownerEmail));
    }

    // DELETE /hostels/{id} — owner deletes their listing
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteHostel(
            @PathVariable Long id,
            @AuthenticationPrincipal String ownerEmail) {

        hostelService.deleteHostel(id, ownerEmail);
        return ResponseEntity.noContent().build();
    }
}