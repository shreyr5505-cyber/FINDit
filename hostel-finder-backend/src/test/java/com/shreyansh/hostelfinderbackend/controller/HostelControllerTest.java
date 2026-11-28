package com.shreyansh.hostelfinderbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreyansh.hostelfinderbackend.dto.HostelRequest;
import com.shreyansh.hostelfinderbackend.dto.HostelResponse;
import com.shreyansh.hostelfinderbackend.dto.PagedResponse;
import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.security.JwtService;
import com.shreyansh.hostelfinderbackend.service.HostelService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(HostelController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("HostelController Tests")
class HostelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HostelService hostelService;

    @MockitoBean
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();


    // ─────────────────────────────────────────────────────────────
    // GET /hostels
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /hostels: returns paginated hostels")
    void getHostels_returns200() throws Exception {

        HostelResponse hostel = new HostelResponse();
        hostel.setId(1L);
        hostel.setName("Sunrise Hostel");
        hostel.setCity("Bhopal");
        hostel.setRentPerMonth(7000.0);
        hostel.setGenderPreference(GenderPreference.CO_ED);

        PagedResponse<HostelResponse> paged = new PagedResponse<>();
        paged.setContent(List.of(hostel));
        paged.setCurrentPage(0);
        paged.setPageSize(10);
        paged.setTotalElements(1);
        paged.setTotalPages(1);
        paged.setFirst(true);
        paged.setLast(true);

        when(hostelService.searchHostels(
                any(), any(), any(), any(),
                anyInt(), anyInt(), anyString(), anyString()
        )).thenReturn(paged);

        mockMvc.perform(get("/hostels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].name")
                        .value("Sunrise Hostel"))
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.totalElements").value(1));
    }


    @Test
    @DisplayName("GET /hostels: forwards filters and pagination to service")
    void getHostels_withFilters_forwardsParams() throws Exception {

        PagedResponse<HostelResponse> paged = new PagedResponse<>();
        paged.setContent(Collections.emptyList());
        paged.setCurrentPage(0);
        paged.setPageSize(5);
        paged.setTotalElements(0);
        paged.setTotalPages(0);

        when(hostelService.searchHostels(
                eq("Bhopal"),
                isNull(),
                eq(8000.0),
                eq(GenderPreference.MALE),
                eq(0),
                eq(5),
                eq("rentPerMonth"),
                eq("asc")
        )).thenReturn(paged);

        mockMvc.perform(
                        get("/hostels")
                                .param("city", "Bhopal")
                                .param("maxRent", "8000")
                                .param("genderPreference", "MALE")
                                .param("page", "0")
                                .param("size", "5")
                                .param("sortBy", "rentPerMonth")
                                .param("sortDir", "asc")
                )
                .andExpect(status().isOk());

        verify(hostelService).searchHostels(
                "Bhopal",
                null,
                8000.0,
                GenderPreference.MALE,
                0,
                5,
                "rentPerMonth",
                "asc"
        );
    }


    // ─────────────────────────────────────────────────────────────
    // GET /hostels/{id}
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /hostels/{id}: returns hostel")
    void getHostelById_returns200() throws Exception {

        HostelResponse response = new HostelResponse();
        response.setId(1L);
        response.setName("Sunrise Hostel");
        response.setCity("Bhopal");

        when(hostelService.getHostelById(1L))
                .thenReturn(response);

        mockMvc.perform(get("/hostels/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Sunrise Hostel"))
                .andExpect(jsonPath("$.city").value("Bhopal"));
    }


    @Test
    @DisplayName("GET /hostels/{id}: missing hostel returns 404")
    void getHostelById_notFound_returns404() throws Exception {

        when(hostelService.getHostelById(99L))
                .thenThrow(
                        new ResourceNotFoundException(
                                "Hostel not found with id: 99"
                        )
                );

        mockMvc.perform(get("/hostels/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Hostel not found with id: 99"));
    }


    // ─────────────────────────────────────────────────────────────
    // POST /hostels
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /hostels: valid request returns 201")
    void createHostel_validRequest_returns201() throws Exception {

        HostelRequest request = buildHostelRequest();

        HostelResponse response = new HostelResponse();
        response.setId(1L);
        response.setName("Sunrise Hostel");
        response.setCity("Bhopal");

        when(hostelService.createHostel(
                any(HostelRequest.class),
                any()
        )).thenReturn(response);

        mockMvc.perform(
                        post("/hostels")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name")
                        .value("Sunrise Hostel"));
    }


    @Test
    @DisplayName("POST /hostels: invalid request returns 400")
    void createHostel_invalidRequest_returns400() throws Exception {

        HostelRequest request = buildHostelRequest();

        request.setName("");
        request.setRentPerMonth(-100.0);

        mockMvc.perform(
                        post("/hostels")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());
    }


    // ─────────────────────────────────────────────────────────────
    // PUT /hostels/{id}
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /hostels/{id}: valid request returns 200")
    void updateHostel_validRequest_returns200() throws Exception {

        HostelRequest request = buildHostelRequest();

        HostelResponse response = new HostelResponse();
        response.setId(1L);
        response.setName("Updated Hostel");
        response.setCity("Bhopal");

        when(hostelService.updateHostel(
                eq(1L),
                any(HostelRequest.class),
                any()
        )).thenReturn(response);

        mockMvc.perform(
                        put("/hostels/1")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name")
                        .value("Updated Hostel"));
    }


    @Test
    @DisplayName("PUT /hostels/{id}: service ownership failure returns 400")
    void updateHostel_notOwner_returns400() throws Exception {

        HostelRequest request = buildHostelRequest();

        when(hostelService.updateHostel(
                eq(1L),
                any(HostelRequest.class),
                any()
        )).thenThrow(
                new BadRequestException(
                        "Access denied: you do not own this hostel."
                )
        );

        mockMvc.perform(
                        put("/hostels/1")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Access denied: you do not own this hostel."));
    }


    // ─────────────────────────────────────────────────────────────
    // DELETE /hostels/{id}
    // ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /hostels/{id}: successful deletion returns 204")
    void deleteHostel_returns204() throws Exception {

        doNothing()
                .when(hostelService)
                .deleteHostel(eq(1L), any());

        mockMvc.perform(delete("/hostels/1"))
                .andExpect(status().isNoContent());

        verify(hostelService)
                .deleteHostel(eq(1L), any());
    }


    @Test
    @DisplayName("DELETE /hostels/{id}: missing hostel returns 404")
    void deleteHostel_notFound_returns404() throws Exception {

        doThrow(
                new ResourceNotFoundException(
                        "Hostel not found with id: 99"
                )
        )
                .when(hostelService)
                .deleteHostel(eq(99L), any());

        mockMvc.perform(delete("/hostels/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Hostel not found with id: 99"));
    }


    // ─────────────────────────────────────────────────────────────
    // Test data helper
    // ─────────────────────────────────────────────────────────────

    private HostelRequest buildHostelRequest() {

        HostelRequest request = new HostelRequest();

        request.setName("Sunrise Hostel");
        request.setDescription("Good hostel near college");
        request.setAddress("MP Nagar");
        request.setCity("Bhopal");
        request.setRentPerMonth(7000.0);
        request.setGenderPreference(GenderPreference.CO_ED);
        request.setAmenities(List.of("WiFi", "Food"));
        request.setContactName("Test Owner");
        request.setContactPhone("9876543210");
        request.setContactEmail("owner@test.com");
        request.setTotalRooms(10);
        request.setAvailableRooms(5);

        return request;
    }
}