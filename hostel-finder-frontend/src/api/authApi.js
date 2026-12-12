import { hostelClient } from './clients.js';

export async function login({ email, password }) {
    const { data } = await hostelClient.post('/users/login', { email: email.trim(), password });
    return data;
}

// Public registration is for students and owners only; the backend refuses ADMIN.
export async function register({ fullName, email, password, role }) {
    const { data } = await hostelClient.post('/users/register', {
        fullName: fullName.trim(),
        email: email.trim(),
        password,
        role,
    });
    return data;
}
