import axios from 'axios';
import { clearSession, getToken } from '../auth/session.js';
import { isTokenExpired } from '../auth/token.js';

// VITE_API_BASE_URL is the old single-backend setting; it still works for the Hostel Service.
export const HOSTEL_API_URL =
    import.meta.env.VITE_HOSTEL_API_BASE_URL || import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081';
export const BOOKING_API_URL = import.meta.env.VITE_BOOKING_API_BASE_URL || 'http://localhost:8082';

// Both services accept the same JWT, so both clients send it the same way.
function createClient(baseURL) {
    const client = axios.create({ baseURL, timeout: 10000 });

    client.interceptors.request.use((config) => {
        const token = getToken();
        if (!token) return config;

        if (isTokenExpired(token)) {
            // Do not send a token the server will refuse. Ending the session sends the user to login.
            clearSession({ expired: true });
            return config;
        }

        config.headers.Authorization = `Bearer ${token}`;
        return config;
    });

    client.interceptors.response.use(
        (response) => response,
        (error) => {
            // 401 on a request that carried a token means the token was rejected.
            const sentToken = Boolean(error.config?.headers?.Authorization);
            if (error.response?.status === 401 && sentToken) {
                clearSession({ expired: true });
            }
            return Promise.reject(error);
        },
    );

    return client;
}

export const hostelClient = createClient(HOSTEL_API_URL);
export const bookingClient = createClient(BOOKING_API_URL);
