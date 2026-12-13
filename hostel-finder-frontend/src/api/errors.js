// Turns an Axios error from either service into text for the user.
// Both services answer errors as { timestamp, status, error, message }; the Booking Service
// adds { fieldErrors: { field: message } } for validation failures.

const FALLBACKS = {
    400: 'The request was not accepted. Please check what you entered.',
    401: 'Please log in again to continue.',
    403: 'You do not have permission to do that.',
    404: 'We could not find what you asked for.',
    409: 'That could not be done because of the current state. Please refresh and try again.',
};

export function getErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
    if (error?.response) {
        const { status, data } = error.response;
        const message = data?.message;
        if (typeof message === 'string' && message.trim()) {
            return message;
        }
        if (status >= 500) {
            return 'The server ran into a problem. Please try again in a moment.';
        }
        return FALLBACKS[status] ?? fallback;
    }

    if (error?.code === 'ECONNABORTED') {
        return 'The server took too long to respond. Please try again.';
    }
    if (error?.request) {
        return 'Cannot reach the server. Check your connection and that the backend is running.';
    }
    return error?.message || fallback;
}

// { field: message } from a validation failure, or {} if the response has none.
export function getFieldErrors(error) {
    const fieldErrors = error?.response?.data?.fieldErrors;
    return fieldErrors && typeof fieldErrors === 'object' ? fieldErrors : {};
}

export function getErrorStatus(error) {
    return error?.response?.status ?? null;
}
