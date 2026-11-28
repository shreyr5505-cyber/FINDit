package com.shreyansh.hostelfinderbackend.dto;

import com.shreyansh.hostelfinderbackend.entity.Favorite;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FavoriteResponse {

    private Long FavoriteId;
    private LocalDateTime FavoritedAt;
    private HostelResponse hostel;      // reuses the existing HostelResponse shape

    public static FavoriteResponse from(Favorite favourite) {
        FavoriteResponse response = new FavoriteResponse();
        response.setFavoriteId(favourite.getId());
        response.setFavoritedAt(favourite.getCreatedAt());
        response.setHostel(HostelResponse.from(favourite.getHostel()));
        return response;
    }
}