package com.shreyansh.hostelfinderbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreyansh.hostelfinderbackend.dto.FavoriteResponse;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.service.FavoriteService;
import com.shreyansh.hostelfinderbackend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FavoriteController.class)
@AutoConfigureMockMvc(addFilters = false)
class FavoriteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FavoriteService favoriteService;

    @MockitoBean
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private FavoriteResponse createResponse() {
        FavoriteResponse response = new FavoriteResponse();
        response.setFavoriteId(1L);
        response.setFavoritedAt(null);
        return response;
    }

    // ---------------------------------------------------------
    // ADD FAVORITE
    // ---------------------------------------------------------

    @Test
    void addFavorite_shouldReturn201() throws Exception {

        FavoriteResponse response = createResponse();

        when(favoriteService.addFavorite(1L, null))
                .thenReturn(response);

        mockMvc.perform(
                        post("/hostels/1/favorite")
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.FavoriteId").value(1));

        verify(favoriteService)
                .addFavorite(1L, null);
    }

    // ---------------------------------------------------------
    // REMOVE FAVORITE
    // ---------------------------------------------------------

    @Test
    void removeFavorite_shouldReturn204() throws Exception {

        doNothing().when(favoriteService)
                .removeFavorite(1L, null);

        mockMvc.perform(
                        delete("/hostels/1/favorite")
                )
                .andExpect(status().isNoContent());

        verify(favoriteService)
                .removeFavorite(1L, null);
    }

    @Test
    void removeFavorite_shouldReturn404_whenFavoriteNotFound() throws Exception {

        doThrow(
                new ResourceNotFoundException(
                        "Favorite not found — hostel may not be in your saved list."
                )
        ).when(favoriteService)
                .removeFavorite(99L, null);

        mockMvc.perform(
                        delete("/hostels/99/favorite")
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message")
                        .value("Favorite not found — hostel may not be in your saved list."));
    }

    // ---------------------------------------------------------
    // GET MY FAVORITES
    // ---------------------------------------------------------

    @Test
    void getMyFavorites_shouldReturn200() throws Exception {

        FavoriteResponse response = createResponse();

        when(favoriteService.getMyFavorites(null))
                .thenReturn(List.of(response));

        mockMvc.perform(
                        get("/users/me/favorites")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].FavoriteId").value(1));

        verify(favoriteService)
                .getMyFavorites(null);
    }

    @Test
    void getMyFavorites_shouldReturnEmptyList() throws Exception {

        when(favoriteService.getMyFavorites(null))
                .thenReturn(List.of());

        mockMvc.perform(
                        get("/users/me/favorites")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        verify(favoriteService)
                .getMyFavorites(null);
    }

    // ---------------------------------------------------------
    // ADD FAVORITE — NOT FOUND
    // ---------------------------------------------------------

    @Test
    void addFavorite_shouldReturn404_whenHostelNotFound() throws Exception {

        when(favoriteService.addFavorite(99L, null))
                .thenThrow(
                        new ResourceNotFoundException("Hostel not found: 99")
                );

        mockMvc.perform(
                        post("/hostels/99/favorite")
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message")
                        .value("Hostel not found: 99"));
    }

    // ---------------------------------------------------------
    // ADD FAVORITE — DUPLICATE
    // ---------------------------------------------------------

    @Test
    void addFavorite_shouldReturn400_whenAlreadyFavorited() throws Exception {

        when(favoriteService.addFavorite(1L, null))
                .thenThrow(
                        new com.shreyansh.hostelfinderbackend.exception.BadRequestException(
                                "You have already saved this hostel."
                        )
                );

        mockMvc.perform(
                        post("/hostels/1/favorite")
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("You have already saved this hostel."));
    }

    // ---------------------------------------------------------
    // GET MY FAVORITES — NOT FOUND
    // ---------------------------------------------------------

    @Test
    void getMyFavorites_shouldReturn404_whenUserNotFound() throws Exception {

        when(favoriteService.getMyFavorites(null))
                .thenThrow(
                        new ResourceNotFoundException(
                                "User not found: test@example.com"
                        )
                );

        mockMvc.perform(
                        get("/users/me/favorites")
                )
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------
    // REMOVE FAVORITE — HOSTEL NOT FOUND
    // ---------------------------------------------------------

    @Test
    void removeFavorite_shouldReturn404_whenFavoriteDoesNotExist() throws Exception {

        doThrow(
                new ResourceNotFoundException(
                        "Favorite not found — hostel may not be in your saved list."
                )
        ).when(favoriteService)
                .removeFavorite(99L, null);

        mockMvc.perform(
                        delete("/hostels/99/favorite")
                )
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------
    // SERVICE INTERACTION CHECK
    // ---------------------------------------------------------

    @Test
    void addFavorite_shouldCallServiceWithCorrectHostelId() throws Exception {

        FavoriteResponse response = createResponse();

        when(favoriteService.addFavorite(5L, null))
                .thenReturn(response);

        mockMvc.perform(
                        post("/hostels/5/favorite")
                )
                .andExpect(status().isCreated());

        verify(favoriteService)
                .addFavorite(eq(5L), isNull());
    }
}