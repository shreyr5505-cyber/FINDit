import { useState } from 'react';
import { Link, NavLink } from 'react-router-dom';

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

function Navbar() {
    const [menuOpen, setMenuOpen] = useState(false);

    const closeMenu = () => setMenuOpen(false);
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
                    </ul>

                    <div className="navbar__auth">
                        <Link to="/login" className="btn btn-outline" onClick={closeMenu}>
                            Login
                        </Link>
                        <Link to="/register" className="btn btn-primary" onClick={closeMenu}>
                            Register
                        </Link>
                    </div>
                </nav>
            </div>
        </header>
    );
}

export default Navbar;