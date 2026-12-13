import { useState } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import useAuth from '../auth/useAuth.js';
import { resolveRedirect } from '../auth/paths.js';
import useAsyncAction from '../hooks/useAsyncAction.js';
import FormField from '../components/common/FormField.jsx';
import Notice from '../components/common/Notice.jsx';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function validate({ email, password }) {
    const errors = {};
    if (!email.trim()) errors.email = 'Enter your email address.';
    else if (!EMAIL_PATTERN.test(email.trim())) errors.email = 'Enter a valid email address.';
    if (!password) errors.password = 'Enter your password.';
    return errors;
}

function LoginPage() {
    const { login, isAuthenticated, user, sessionExpired } = useAuth();
    const location = useLocation();
    const { busy, error, run } = useAsyncAction();

    const [values, setValues] = useState({ email: location.state?.email ?? '', password: '' });
    const [errors, setErrors] = useState({});

    // Already signed in (including right after a successful login): go where they were headed.
    if (isAuthenticated) {
        return <Navigate to={resolveRedirect(location.state?.from, user.role)} replace />;
    }

    const handleChange = (event) => {
        const { name, value } = event.target;
        setValues((previous) => ({ ...previous, [name]: value }));
    };

    const handleSubmit = async (event) => {
        event.preventDefault();
        const found = validate(values);
        setErrors(found);
        if (Object.keys(found).length > 0) return;

        await run(() => login(values));
    };

    return (
        <section className="auth-page">
            <div className="auth-card">
                <h1>Log in</h1>

                {location.state?.registered && (
                    <Notice variant="success">Your account was created. Log in to continue.</Notice>
                )}
                {sessionExpired && (
                    <Notice variant="info">Your session has ended. Please log in again.</Notice>
                )}
                {location.state?.from && !location.state?.registered && !sessionExpired && (
                    <Notice variant="info">Log in to continue.</Notice>
                )}

                <form onSubmit={handleSubmit} noValidate>
                    <FormField
                        id="login-email"
                        name="email"
                        type="email"
                        label="Email"
                        autoComplete="email"
                        value={values.email}
                        onChange={handleChange}
                        error={errors.email}
                        required
                    />
                    <FormField
                        id="login-password"
                        name="password"
                        type="password"
                        label="Password"
                        autoComplete="current-password"
                        value={values.password}
                        onChange={handleChange}
                        error={errors.password}
                        required
                    />

                    {error && <Notice variant="error">{error}</Notice>}

                    <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
                        {busy ? 'Logging in…' : 'Log in'}
                    </button>
                </form>

                <p className="auth-card__switch">
                    New to FINDit? <Link to="/register">Create an account</Link>
                </p>
            </div>
        </section>
    );
}

export default LoginPage;
