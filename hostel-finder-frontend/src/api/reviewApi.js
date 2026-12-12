import { hostelClient } from './clients.js';

export async function getReviews(hostelId, signal) {
    const { data } = await hostelClient.get(`/hostels/${hostelId}/reviews`, { signal });
    return Array.isArray(data) ? data : [];
}

export async function createReview(hostelId, { rating, comment }) {
    const { data } = await hostelClient.post(`/hostels/${hostelId}/reviews`, {
        rating: Number(rating),
        comment: comment.trim(),
    });
    return data;
}

export async function updateReview(reviewId, { rating, comment }) {
    const { data } = await hostelClient.put(`/reviews/${reviewId}`, {
        rating: Number(rating),
        comment: comment.trim(),
    });
    return data;
}

export async function deleteReview(reviewId) {
    await hostelClient.delete(`/reviews/${reviewId}`);
}
