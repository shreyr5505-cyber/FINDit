import { isTokenExpired } from './token.js';

// The signed-in user's token and profile, kept in localStorage so a refresh does not log them out.
// The password is never stored. (localStorage is readable by any script on the page; that is the
// usual trade-off for a token-based single-page app.)
const STORAGE_KEY = 'findit.session';

function isValidSession(value) {
    return (
        value &&
        typeof value.token === 'string' &&
        value.user &&
        typeof value.user.email === 'string' &&
        typeof value.user.role === 'string'
    );
}

function readStoredSession() {
    if (typeof window === 'undefined') return null;
    try {
        const raw = window.localStorage.getItem(STORAGE_KEY);
        if (!raw) return null;
        const stored = JSON.parse(raw);
        if (!isValidSession(stored) || isTokenExpired(stored.token)) {
            window.localStorage.removeItem(STORAGE_KEY);
            return null;
        }
        return stored;
    } catch {
        return null;
    }
}

function writeStoredSession(session) {
    try {
        if (session) {
            window.localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
        } else {
            window.localStorage.removeItem(STORAGE_KEY);
        }
    } catch {
        // Storage can be unavailable (private mode, quota). The session then lasts until reload.
    }
}

// `expired` is true when the last session ended because the token ran out, so the login page
// can say so. The state object only changes identity when something actually changes.
let state = { session: readStoredSession(), expired: false };
const listeners = new Set();

function setState(next) {
    state = next;
    listeners.forEach((listener) => listener());
}

export function getSessionState() {
    return state;
}

export function getToken() {
    return state.session?.token ?? null;
}

export function subscribeSession(listener) {
    listeners.add(listener);
    return () => listeners.delete(listener);
}

export function saveSession({ token, user }) {
    const session = {
        token,
        user: { id: user.id, fullName: user.fullName, email: user.email, role: user.role },
    };
    writeStoredSession(session);
    setState({ session, expired: false });
}

export function clearSession({ expired = false } = {}) {
    if (!state.session) return;
    writeStoredSession(null);
    setState({ session: null, expired });
}

// Keeps several open tabs in step: logging out (or in) in one tab updates the others.
if (typeof window !== 'undefined') {
    window.addEventListener('storage', (event) => {
        if (event.key === STORAGE_KEY || event.key === null) {
            setState({ session: readStoredSession(), expired: false });
        }
    });
}
