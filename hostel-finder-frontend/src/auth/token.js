// Reads the expiry time (in ms since the epoch) from a JWT payload.
// The signature is NOT checked here: the servers do that. This only lets the app notice
// an expired session early instead of sending a token that will be refused.
export function getTokenExpiry(token) {
    try {
        const payload = token.split('.')[1];
        const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'));
        const { exp } = JSON.parse(json);
        return typeof exp === 'number' ? exp * 1000 : null;
    } catch {
        return null;
    }
}

export function isTokenExpired(token, now = Date.now()) {
    const expiry = getTokenExpiry(token);
    return expiry !== null && expiry <= now;
}
