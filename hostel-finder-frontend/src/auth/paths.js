// Where each role lands after logging in when there is no page they were trying to reach.
export function homePathFor(role) {
    switch (role) {
        case 'OWNER':
            return '/owner';
        case 'ADMIN':
            return '/admin';
        default:
            return '/hostels';
    }
}

const AUTH_PAGES = ['/login', '/register'];

// `from` is the location a protected route sent the visitor away from.
export function resolveRedirect(from, role) {
    if (from?.pathname && !AUTH_PAGES.includes(from.pathname)) {
        return `${from.pathname}${from.search ?? ''}${from.hash ?? ''}`;
    }
    return homePathFor(role);
}
