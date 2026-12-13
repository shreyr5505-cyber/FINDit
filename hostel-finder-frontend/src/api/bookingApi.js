import { bookingClient } from './clients.js';

export const BOOKING_PAGE_SIZE = 10;

export const BOOKING_STATUSES = ['PENDING', 'CONFIRMED', 'REJECTED', 'CANCELLED'];

function normalizePage(data) {
    return {
        items: Array.isArray(data?.content) ? data.content : [],
        totalPages: data?.totalPages ?? 1,
        totalElements: data?.totalElements ?? 0,
    };
}

// `page` is 1-based here; the Booking Service counts pages from 0.
export async function getMyBookings({ page = 1, size = BOOKING_PAGE_SIZE } = {}, signal) {
    const { data } = await bookingClient.get('/bookings/my', {
        params: { page: page - 1, size },
        signal,
    });
    return normalizePage(data);
}

export async function createBooking({ hostelId, notes }) {
    const body = { hostelId: Number(hostelId) };
    const trimmed = notes?.trim();
    if (trimmed) body.notes = trimmed;
    const { data } = await bookingClient.post('/bookings', body);
    return data;
}

export async function cancelBooking(id) {
    const { data } = await bookingClient.patch(`/bookings/${id}/cancel`);
    return data;
}

// ── Owner side ───────────────────────────────────────────────────────────────

export async function getOwnerBookings({ status = '', page = 1, size = BOOKING_PAGE_SIZE } = {}, signal) {
    const params = { page: page - 1, size };
    if (status) params.status = status;
    const { data } = await bookingClient.get('/owner/bookings', { params, signal });
    return normalizePage(data);
}

export async function acceptBooking(id) {
    const { data } = await bookingClient.patch(`/owner/bookings/${id}/accept`);
    return data;
}

export async function rejectBooking(id, reason) {
    const trimmed = reason?.trim();
    const { data } = await bookingClient.patch(
        `/owner/bookings/${id}/reject`,
        trimmed ? { reason: trimmed } : {},
    );
    return data;
}
