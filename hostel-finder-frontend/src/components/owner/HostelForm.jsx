import { useState } from 'react';
import { Link } from 'react-router-dom';
import { GENDER_OPTIONS } from '../../api/hostelApi.js';
import { MAX_DESCRIPTION, validateHostelValues } from '../../utils/hostelForm.js';
import FormField from '../common/FormField.jsx';
import Notice from '../common/Notice.jsx';

// Create/edit form for a hostel. Owners enter the total number of rooms only: the number of
// available rooms is worked out by the backend from the total and the confirmed bookings.
function HostelForm({ initialValues, submitLabel, busy, error, hint, onSubmit }) {
    const [values, setValues] = useState(initialValues);
    const [errors, setErrors] = useState({});

    const handleChange = (event) => {
        const { name, value } = event.target;
        setValues((previous) => ({ ...previous, [name]: value }));
    };

    const handleSubmit = (event) => {
        event.preventDefault();
        const found = validateHostelValues(values);
        setErrors(found);
        if (Object.keys(found).length > 0) return;
        onSubmit(values);
    };

    const field = (name) => ({ name, value: values[name], onChange: handleChange, error: errors[name] });

    return (
        <form onSubmit={handleSubmit} noValidate className="hostel-form">
            <FormField id="hostel-name" label="Hostel name" required {...field('name')} />

            <FormField
                id="hostel-description"
                as="textarea"
                rows={4}
                maxLength={MAX_DESCRIPTION}
                label="Description"
                hint="Optional. Tell students what the place is like."
                {...field('description')}
            />

            <div className="form-row">
                <FormField id="hostel-address" label="Address" required {...field('address')} />
                <FormField id="hostel-city" label="City" required {...field('city')} />
            </div>

            <div className="form-row">
                <FormField
                    id="hostel-rent"
                    type="number"
                    min="1"
                    step="any"
                    inputMode="decimal"
                    label="Rent per month (₹)"
                    required
                    {...field('rentPerMonth')}
                />
                <FormField
                    id="hostel-gender"
                    as="select"
                    label="Gender preference"
                    required
                    {...field('genderPreference')}
                >
                    <option value="">Select…</option>
                    {GENDER_OPTIONS.map((option) => (
                        <option key={option.value} value={option.value}>
                            {option.label}
                        </option>
                    ))}
                </FormField>
            </div>

            <FormField
                id="hostel-amenities"
                label="Amenities"
                hint="Separate with commas, for example: WiFi, Mess, Laundry"
                {...field('amenities')}
            />

            <div className="form-row">
                <FormField id="hostel-contact-name" label="Contact name" required {...field('contactName')} />
                <FormField
                    id="hostel-contact-phone"
                    type="tel"
                    label="Contact phone"
                    required
                    {...field('contactPhone')}
                />
            </div>

            <FormField
                id="hostel-contact-email"
                type="email"
                label="Contact email"
                hint="Optional."
                {...field('contactEmail')}
            />

            <FormField
                id="hostel-total-rooms"
                type="number"
                min="1"
                step="1"
                inputMode="numeric"
                label="Total rooms"
                hint={hint}
                required
                {...field('totalRooms')}
            />

            {error && <Notice variant="error">{error}</Notice>}

            <div className="form-actions">
                <button type="submit" className="btn btn-primary" disabled={busy}>
                    {busy ? 'Saving…' : submitLabel}
                </button>
                <Link to="/owner" className="btn btn-outline">
                    Cancel
                </Link>
            </div>
        </form>
    );
}

export default HostelForm;
