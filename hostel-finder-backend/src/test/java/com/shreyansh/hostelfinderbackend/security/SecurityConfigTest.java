package com.shreyansh.hostelfinderbackend.security;

import org.springframework.test.context.ActiveProfiles;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    // ---------------------------------------------------------
    // PUBLIC ENDPOINTS
    // ---------------------------------------------------------

    @Test
    void getHostels_shouldBePublic() throws Exception {

        mockMvc.perform(
                        get("/hostels")
                )
                .andExpect(status().isOk());
    }

    @Test
    void getHostelReviews_shouldBePublic() throws Exception {

        mockMvc.perform(
                        get("/hostels/1/reviews")
                )
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------
    // AUTHENTICATION REQUIRED
    // ---------------------------------------------------------

    @Test
    void getMyHostels_withoutToken_shouldReturn403() throws Exception {

        mockMvc.perform(
                        get("/hostels/my")
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void getMyFavorites_withoutToken_shouldReturn403() throws Exception {

        mockMvc.perform(
                        get("/users/me/favorites")
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void createReview_withoutToken_shouldReturn403() throws Exception {

        mockMvc.perform(
                        post("/hostels/1/reviews")
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void addFavorite_withoutToken_shouldReturn403() throws Exception {

        mockMvc.perform(
                        post("/hostels/1/favorite")
                )
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------
    // ADMIN
    // ---------------------------------------------------------

    @Test
    void adminEndpoint_withoutToken_shouldReturn403() throws Exception {

        mockMvc.perform(
                        get("/admin/test")
                )
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------
    // OWNER
    // ---------------------------------------------------------

    @Test
    void createHostel_withoutToken_shouldReturn403() throws Exception {

        mockMvc.perform(
                        post("/hostels")
                )
                .andExpect(status().isForbidden());
    }
}