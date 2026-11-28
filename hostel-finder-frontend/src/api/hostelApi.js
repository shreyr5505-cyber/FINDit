import apiClient from './axiosClient.js';

export const PAGE_SIZE = 10;

// `value` is what appears in the URL; sortBy/sortDir are what the backend receives.
// Allowed backend sortBy values: id, name, rentPerMonth, city, availableRooms, totalRooms
export const SORT_OPTIONS = [
    { value: 'newest', label: 'Newest listed', sortBy: 'id', sortDir: 'desc' },
    { value: 'rent_asc', label: 'Rent: low to high', sortBy: 'rentPerMonth', sortDir: 'asc' },
    { value: 'rent_desc', label: 'Rent: high to low', sortBy: 'rentPerMonth', sortDir: 'desc' },
    { value: 'name_asc', label: 'Name: A to Z', sortBy: 'name', sortDir: 'asc' },
    { value: 'city_asc', label: 'City: A to Z', sortBy: 'city', sortDir: 'asc' },
    { value: 'rooms_desc', label: 'Most rooms available', sortBy: 'availableRooms', sortDir: 'desc' },
];

export const DEFAULT_SORT = SORT_OPTIONS[0].value;

// Must match the backend's genderPreference values exactly.
export const GENDER_OPTIONS = [
    { value: 'MALE', label: 'Male' },
    { value: 'FEMALE', label: 'Female' },
    { value: 'CO_ED', label: 'Co-ed' },
];

function buildParams(filters) {
    const sort = SORT_OPTIONS.find((option) => option.value === filters.sort) ?? SORT_OPTIONS[0];

    const params = {
        page: filters.page - 1, // URL pages are 1-based, backend pages are 0-based
        size: PAGE_SIZE,
        sortBy: sort.sortBy,
        sortDir: sort.sortDir,
    };

    if (filters.city) params.city = filters.city;
    if (filters.minRent) params.minRent = filters.minRent;
    if (filters.maxRent) params.maxRent = filters.maxRent;
    if (filters.genderPreference) params.genderPreference = filters.genderPreference;

    return params;
}

function normalizeAmenities(amenities) {
    if (Array.isArray(amenities)) {
        return amenities.map((item) => String(item).trim()).filter(Boolean);
    }
    if (typeof amenities === 'string') {
        return amenities
            .split(',')
            .map((item) => item.trim())
            .filter(Boolean);
    }
    return [];
}

function normalizeHostel(raw) {
    return {
        id: raw.id,
        name: raw.name ?? 'Unnamed hostel',
        address: raw.address ?? '',
        city: raw.city ?? '',
        rentPerMonth: raw.rentPerMonth ?? null,
        genderPreference: raw.genderPreference ?? null,
        amenities: normalizeAmenities(raw.amenities),
        availableRooms: raw.availableRooms ?? null,
        totalRooms: raw.totalRooms ?? null,
    };
}

function normalizePage(data) {
    if (Array.isArray(data)) {
        return { items: data.map(normalizeHostel), totalPages: 1, totalElements: data.length };
    }

    const items = (data?.content ?? []).map(normalizeHostel);
    return {
        items,
        totalPages: data?.totalPages ?? 1,
        totalElements: data?.totalElements ?? items.length,
    };
}

export async function getHostels(filters, signal) {
    const { data } = await apiClient.get('/hostels', { params: buildParams(filters), signal });
    return normalizePage(data);
}

export function getApiErrorMessage(error) {
    if (error.response) {
        if (error.response.status >= 500) {
            return 'The server ran into a problem. Please try again in a moment.';
        }
        const serverMessage = error.response.data?.message;
        return typeof serverMessage === 'string' && serverMessage
            ? serverMessage
            : 'We could not load hostels with these settings.';
    }
    return 'Cannot reach the server. Check your connection and that the backend is running.';
}