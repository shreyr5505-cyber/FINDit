import { GENDER_OPTIONS, parseAmenities } from '../api/hostelApi.js';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

// Limits that match the backend's columns.
export const MAX_DESCRIPTION = 1000;
export const MAX_AMENITIES_TEXT = 500;

export const EMPTY_HOSTEL_VALUES = {
    name: '',
    description: '',
    address: '',
    city: '',
    rentPerMonth: '',
    genderPreference: '',
    amenities: '',
    contactName: '',
    contactPhone: '',
    contactEmail: '',
    totalRooms: '',
};

// Form values (all text) from a hostel loaded from the API.
export function hostelToFormValues(hostel) {
    return {
        name: hostel.name ?? '',
        description: hostel.description ?? '',
        address: hostel.address ?? '',
        city: hostel.city ?? '',
        rentPerMonth: hostel.rentPerMonth == null ? '' : String(hostel.rentPerMonth),
        genderPreference: hostel.genderPreference ?? '',
        amenities: (hostel.amenities ?? []).join(', '),
        contactName: hostel.contactName ?? '',
        contactPhone: hostel.contactPhone ?? '',
        contactEmail: hostel.contactEmail ?? '',
        totalRooms: hostel.totalRooms == null ? '' : String(hostel.totalRooms),
    };
}

// Returns { field: message } for everything wrong, or {} when the form can be sent.
export function validateHostelValues(values) {
    const errors = {};

    ['name', 'address', 'city', 'contactName', 'contactPhone'].forEach((field) => {
        if (!values[field].trim()) errors[field] = 'This field is required.';
    });

    const rent = Number(values.rentPerMonth);
    if (values.rentPerMonth.trim() === '' || Number.isNaN(rent)) {
        errors.rentPerMonth = 'Enter the monthly rent.';
    } else if (rent <= 0) {
        errors.rentPerMonth = 'Rent must be more than zero.';
    }

    if (!GENDER_OPTIONS.some((option) => option.value === values.genderPreference)) {
        errors.genderPreference = 'Choose a gender preference.';
    }

    const rooms = Number(values.totalRooms);
    if (values.totalRooms.trim() === '' || Number.isNaN(rooms)) {
        errors.totalRooms = 'Enter the total number of rooms.';
    } else if (!Number.isInteger(rooms) || rooms < 1) {
        errors.totalRooms = 'Total rooms must be a whole number of at least 1.';
    }

    if (values.contactEmail.trim() && !EMAIL_PATTERN.test(values.contactEmail.trim())) {
        errors.contactEmail = 'Enter a valid email address or leave it empty.';
    }

    if (values.description.length > MAX_DESCRIPTION) {
        errors.description = `Use at most ${MAX_DESCRIPTION} characters.`;
    }

    if (parseAmenities(values.amenities).join(',').length > MAX_AMENITIES_TEXT) {
        errors.amenities = 'That is too many amenities. Shorten the list.';
    }

    return errors;
}
