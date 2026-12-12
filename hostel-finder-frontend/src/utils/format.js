import { GENDER_OPTIONS } from '../api/hostelApi.js';

const rentFormatter = new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
});

const dateFormatter = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
const dateTimeFormatter = new Intl.DateTimeFormat('en-IN', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
});

export function formatRent(value) {
    return value == null ? 'Rent on request' : `${rentFormatter.format(value)} / month`;
}

// The services send local date-times such as 2026-12-10T14:03:11.123456; show them as written.
export function formatDate(value) {
    const date = value ? new Date(value) : null;
    return date && !Number.isNaN(date.getTime()) ? dateFormatter.format(date) : '';
}

export function formatDateTime(value) {
    const date = value ? new Date(value) : null;
    return date && !Number.isNaN(date.getTime()) ? dateTimeFormatter.format(date) : '';
}

export function formatLabel(value) {
    const text = String(value).replace(/_/g, ' ').toLowerCase();
    return text.charAt(0).toUpperCase() + text.slice(1);
}

export function genderLabel(value) {
    return GENDER_OPTIONS.find((option) => option.value === value)?.label ?? formatLabel(value);
}
