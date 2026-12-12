import { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import useAuth from '../../auth/useAuth.js';

function BrandIcon() {
    return (
        <svg width="24" height="24" viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <path
                d="M3 11.5 12 4l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1v-8.5Z"
                fill="currentColor"
            />
        </svg>
    );
}

const ROLE_LABELS = { STUDENT: 'Student', OWNER: 'Owner', ADMIN: 'Admin' };

// Links shown only to a signed-in role.
const ROLE_LINKS = {
    STUDENT: [
        { to: '/favorites', label: 'Favorites' },
        { to: '/my-bookings', label: 'My Bookings' },
    ],
    OWNER: [{ to: '/owner', label: 'Owner Dashboard' }],
    ADMIN: [{ to: '/admin', label: 'Admin' }],
};

function Navbar() {
    const [menuOpen, setMenuOpen] = useState(false);
    const { isAuthenticated, user, logout } = useAuth();
    const navigate = useNavigate();

    const closeMenu = () => setMenuOpen(false);

    const handleLogout = () => {
        closeMenu();
        navigate('/');
        logout();
    };

    const roleLinks = isAuthenticated ? (ROLE_LINKS[user.role] ?? []) : [];
    const linkClass = ({ isActive }) => `navbar__link${isActive ? ' active' : ''}`;

    return (
        <header className="navbar">
            <div className="container navbar__inner">
                <Link to="/" className="navbar__brand" onClick={closeMenu}>
                    <BrandIcon />
                    FINDit
                </Link>

                <button
                    type="button"
                    className="navbar__toggle"
                    aria-expanded={menuOpen}
                    aria-controls="primary-nav"
                    onClick={() => setMenuOpen((open) => !open)}
                >
                    {menuOpen ? 'Close' : 'Menu'}
                </button>

                <nav
                    id="primary-nav"
                    aria-label="Main navigation"
                    className={`navbar__nav${menuOpen ? ' is-open' : ''}`}
                >
                    <ul className="navbar__links">
                        <li>
                            <NavLink to="/" end className={linkClass} onClick={closeMenu}>
                                Home
                            </NavLink>
                        </li>
                        <li>
                            <NavLink to="/hostels" className={linkClass} onClick={closeMenu}>
                                Find Hostels
                            </NavLink>
                        </li>
                        {roleLinks.map((link) => (
                            <li key={link.to}>
                                <NavLink to={link.to} className={linkClass} onClick={closeMenu}>
                                    {link.label}
                                </NavLink>
                            </li>
                        ))}
                    </ul>

                    <div className="navbar__auth">
                        {isAuthenticated ? (
                            <>
                                <span className="navbar__user">
                                    {user.fullName}
                                    <span className="badge">{ROLE_LABELS[user.role] ?? user.role}</span>
                                </span>
                                <button type="button" className="btn btn-outline" onClick={handleLogout}>
                                    Log out
                                </button>
                            </>
                        ) : (
                            <>
                                <Link to="/login" className="btn btn-outline" onClick={closeMenu}>
                                    Login
                                </Link>
                                <Link to="/register" className="btn btn-primary" onClick={closeMenu}>
                                    Register
                                </Link>
                            </>
                        )}
                    </div>
                </nav>
            </div>
        </header>
    );
}

export default Navbar;