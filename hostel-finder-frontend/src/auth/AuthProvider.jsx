import { useCallback, useEffect, useMemo, useSyncExternalStore } from 'react';
import { login as loginRequest } from '../api/authApi.js';
import AuthContext from './AuthContext.js';
import { clearSession, getSessionState, saveSession, subscribeSession } from './session.js';
import { getTokenExpiry } from './token.js';

const MAX_TIMER_MS = 2 ** 31 - 1;

function AuthProvider({ children }) {
    const { session, expired } = useSyncExternalStore(subscribeSession, getSessionState);

    // Sign the user out at the moment their token runs out, even if they are idle.
    useEffect(() => {
        if (!session) return undefined;
        const expiry = getTokenExpiry(session.token);
        if (expiry === null) return undefined;
        const delay = Math.max(expiry - Date.now(), 0);
        if (delay > MAX_TIMER_MS) return undefined;
        const timer = setTimeout(() => clearSession({ expired: true }), delay);
        return () => clearTimeout(timer);
    }, [session]);

    const login = useCallback(async ({ email, password }) => {
        const data = await loginRequest({ email, password });
        if (!data?.token || !data?.role || !data?.email) {
            throw new Error('The server sent an unexpected login response.');
        }
        saveSession({
            token: data.token,
            user: { id: data.id, fullName: data.fullName, email: data.email, role: data.role },
        });
    }, []);

    const logout = useCallback(() => clearSession(), []);

    const value = useMemo(
        () => ({
            user: session?.user ?? null,
            isAuthenticated: session !== null,
            sessionExpired: expired,
            login,
            logout,
        }),
        [session, expired, login, logout],
    );

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export default AuthProvider;
