import { hostelClient } from './clients.js';
import { normalizeHostelDetail } from './hostelApi.js';

export async function getMyFavorites(signal) {
    const { data } = await hostelClient.get('/users/me/favorites', { signal });
    return (Array.isArray(data) ? data : [])
        .filter((favorite) => favorite?.hostel)
        .map((favorite) => ({
            // The backend names this field with a capital letter in the Java class; accept either spelling.
            favoriteId: favorite.favoriteId ?? favorite.FavoriteId ?? favorite.hostel.id,
            favoritedAt: favorite.favoritedAt ?? favorite.FavoritedAt ?? null,
            hostel: normalizeHostelDetail(favorite.hostel),
        }));
}

export async function addFavorite(hostelId) {
    await hostelClient.post(`/hostels/${hostelId}/favorite`);
}

export async function removeFavorite(hostelId) {
    await hostelClient.delete(`/hostels/${hostelId}/favorite`);
}
