import { hostelClient } from './clients.js';

// The only admin endpoint the backend has so far: it confirms the caller is an admin.
export async function getAdminTest(signal) {
    const { data } = await hostelClient.get('/admin/test', { signal });
    return typeof data === 'string' ? data : '';
}
