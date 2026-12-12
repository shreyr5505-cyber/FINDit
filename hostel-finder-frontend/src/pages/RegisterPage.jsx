import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { register } from '../api/authApi.js';
import useAuth from '../auth/useAuth.js';
import { homePathFor } from '../auth/paths.js';
import useAsyncAction from '../hooks/useAsyncAction.js';
import FormField from '../components/common/FormField.jsx';
import Notice from '../components/common/Notice.jsx';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const MIN_PASSWORD_LENGTH = 6; // the backend's minimum

// Only these two roles can be chosen publicly. Admin accounts are never created here.
const ROLE_CHOICES = [
    { value: 'STUDENT', label: 'Student', description: 'Find hostels, save favorites and request bookings.' },
    { value: 'OWNER', label: 'Hostel owner', description: 'List hostels and manage booking requests.' },
];

function validate(values) {
    const errors = {};
    if (!values.fullName.trim()) errors.fullName = 'Enter your full name.';
    if (!values.email.trim()) errors.email = 'Enter your email address.';
    else if (!EMAIL_PATTERN.test(values.email.trim())) errors.email = 'Enter a valid email address.';
    if (!values.password) errors.password = 'Choose a password.';
    else if (values.password.length < MIN_PASSWORD_LENGTH) {
        errors.password = `Use at least ${MIN_PASSWORD_LENGTH} characters.`;
    }
    if (values.confirmPassword !== values.password) errors.confirmPassword = 'The passwords do not match.';
    return errors;
}

function RegisterPage() {
    const { isAuthenticated, user } = useAuth();
    const navigate = useNavigate();
    const { busy, error, run } = useAsyncAction();

    const [values, setValues] = useState({
        fullName: '',
        email: '',
        password: '',
        confirmPassword: '',
        role: 'STUDENT',
    });
    const [errors, setErrors] = useState({});

    if (isAuthenticated) {
        return <Navigate to={homePathFor(user.role)} replace />;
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

        const outcome = await run(() => register(values));
        if (outcome.ok) {
            // Registration gives back a profile, not a token: log in next.
            navigate('/login', { replace: true, state: { registered: true, email: values.email.trim() } });
        }
    };

    return (
        <section className="auth-page">
            <div className="auth-card">
                <h1>Create an account</h1>

                <form onSubmit={handleSubmit} noValidate>
                    <FormField
                        id="register-name"
                        name="fullName"
                        label="Full name"
                        autoComplete="name"
                        value={values.fullName}
                        onChange={handleChange}
                        error={errors.fullName}
                        required
                    />
                    <FormField
                        id="register-email"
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
                        id="register-password"
                        name="password"
                        type="password"
                        label="Password"
                        autoComplete="new-password"
                        hint={`At least ${MIN_PASSWORD_LENGTH} characters.`}
                        value={values.password}
                        onChange={handleChange}
                        error={errors.password}
                        required
                    />
                    <FormField
                        id="register-confirm"
                        name="confirmPassword"
                        type="password"
                        label="Confirm password"
                        autoComplete="new-password"
                        value={values.confirmPassword}
                        onChange={handleChange}
                        error={errors.confirmPassword}
                        required
                    />

                    <fieldset className="choice-group">
                        <legend>I am a</legend>
                        {ROLE_CHOICES.map((choice) => (
                            <label key={choice.value} className="choice">
                                <input
                                    type="radio"
                                    name="role"
                                    value={choice.value}
                                    checked={values.role === choice.value}
                                    onChange={handleChange}
                                />
                                <span>
                                    <strong>{choice.label}</strong>
                                    <span className="choice__description">{choice.description}</span>
                                </span>
                            </label>
                        ))}
                    </fieldset>

                    {error && <Notice variant="error">{error}</Notice>}

                    <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
                        {busy ? 'Creating account…' : 'Create account'}
                    </button>
                </form>

                <p className="auth-card__switch">
                    Already have an account? <Link to="/login">Log in</Link>
                </p>
            </div>
        </section>
    );
}

export default RegisterPage;
