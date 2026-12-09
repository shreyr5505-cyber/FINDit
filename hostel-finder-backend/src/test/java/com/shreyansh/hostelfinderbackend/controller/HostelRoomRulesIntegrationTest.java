package com.shreyansh.hostelfinderbackend.controller;

import com.shreyansh.hostelfinderbackend.security.JwtService;
import com.shreyansh.hostelfinderbackend.service.RoomReservationService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
/**
 * Owners set capacity only. availableRooms is derived from totalRooms and the rooms held by
 * confirmed bookings, and anything an owner sends for it is ignored.
 */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class HostelRoomRulesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private RoomReservationService roomReservationService;

    private String ownerToken() {
        return "Bearer " + jwtService.generateToken("owner@test.com", "OWNER");
    }

    private static String hostelJson(int totalRooms, String extra) {
        return """
                {
                    "name": "Room Rules Hostel",
                    "description": "Test",
                    "address": "Test Address",
                    "city": "Bhopal",
                    "rentPerMonth": 7000,
                    "genderPreference": "CO_ED",
                    "amenities": ["WiFi"],
                    "contactName": "Test Owner",
                    "contactPhone": "9999999999",
                    "contactEmail": "owner@test.com",
                    "totalRooms": %d%s
                }
                """.formatted(totalRooms, extra);
    }

    private ResultActions update(Long id, String json) throws Exception {
        return mockMvc.perform(put("/hostels/" + id)
                .header("Authorization", ownerToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private Long createHostel(int totalRooms, String extra) throws Exception {
        String body = mockMvc.perform(post("/hostels")
                        .header("Authorization", ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(hostelJson(totalRooms, extra)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void newHostel_hasEveryRoomAvailable_whateverTheRequestSaysAboutAvailability() throws Exception {
        String body = mockMvc.perform(post("/hostels")
                        .header("Authorization", ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(hostelJson(10, ", \"availableRooms\": 1")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalRooms").value(10))
                .andExpect(jsonPath("$.availableRooms").value(10))
                .andReturn().getResponse().getContentAsString();

        // sanity: the stored hostel agrees
        Long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/hostels/" + id))
                .andExpect(jsonPath("$.availableRooms").value(10));
    }

    @Test
    void update_ignoresAnAvailableRoomsValueSentByTheOwner() throws Exception {
        Long id = createHostel(10, "");

        update(id, hostelJson(10, ", \"availableRooms\": 1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRooms").value(10))
                .andExpect(jsonPath("$.availableRooms").value(10));
    }

    @Test
    void update_recalculatesAvailableRoomsFromTotalAndReservedRooms() throws Exception {
        Long id = createHostel(10, "");
        for (long booking = 1; booking <= 3; booking++) {
            roomReservationService.reserve(id, 50_000 + booking, 1);
        }

        update(id, hostelJson(20, ", \"availableRooms\": 1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRooms").value(20))
                .andExpect(jsonPath("$.availableRooms").value(17));

        update(id, hostelJson(3, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableRooms").value(0));

        update(id, hostelJson(5, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableRooms").value(2));
    }

    @Test
    void update_cannotReduceTotalRoomsBelowTheReservedRooms() throws Exception {
        Long id = createHostel(10, "");
        for (long booking = 1; booking <= 3; booking++) {
            roomReservationService.reserve(id, 60_000 + booking, 1);
        }

        update(id, hostelJson(2, ""))
                .andExpect(status().isBadRequest());

        // nothing changed
        update(id, hostelJson(10, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableRooms").value(7));
    }

    @Test
    void update_afterARoomIsReleased_availabilityGrowsAgain() throws Exception {
        Long id = createHostel(4, "");
        roomReservationService.reserve(id, 70_001L, 1);
        roomReservationService.reserve(id, 70_002L, 1);
        roomReservationService.release(id, 70_001L, 1);

        update(id, hostelJson(4, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableRooms").value(3));
        update(id, hostelJson(1, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableRooms").value(0));
        update(id, hostelJson(0, ""))
                .andExpect(status().isBadRequest());
    }


    @Test
    void delete_cannotDeleteHostelWithConfirmedReservations() throws Exception {
        Long id = createHostel(5, "");
        roomReservationService.reserve(id, 80_001L, 1);

        mockMvc.perform(delete("/hostels/" + id)
                        .header("Authorization", ownerToken()))
                .andExpect(status().isBadRequest());

        // Hostel must still exist.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/hostels/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableRooms").value(4));
    }

    @Test
    void delete_allowsDeletionWhenReservationsAreReleased() throws Exception {
        Long id = createHostel(5, "");
        roomReservationService.reserve(id, 80_002L, 1);
        roomReservationService.release(id, 80_002L, 1);

        mockMvc.perform(delete("/hostels/" + id)
                        .header("Authorization", ownerToken()))
                .andExpect(status().isNoContent());
    }
}
