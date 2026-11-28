import { useState } from 'react';
import { GENDER_OPTIONS } from '../../api/hostelApi.js';

// The parent gives this component a `key` based on the applied filters,
// so the draft values reset automatically when the URL changes.
function HostelFilters({ values, onApply, onReset }) {
    const [draft, setDraft] = useState({
        city: values.city,
        minRent: values.minRent,
        maxRent: values.maxRent,
        genderPreference: values.genderPreference,
    });
    const [error, setError] = useState('');

    const handleChange = (event) => {
        const { name, value } = event.target;
        setDraft((previous) => ({ ...previous, [name]: value }));
    };

    const handleSubmit = (event) => {
        event.preventDefault();

        if (draft.minRent !== '' && draft.maxRent !== '' && Number(draft.minRent) > Number(draft.maxRent)) {
            setError('Minimum rent cannot be higher than maximum rent.');
            return;
        }

        setError('');
        onApply({ ...draft, city: draft.city.trim() });
    };

    return (
        <form className="filters" onSubmit={handleSubmit}>
            <h2 className="filters__title">Filters</h2>

            <div className="form-field">
                <label htmlFor="filter-city">City</label>
                <input
                    id="filter-city"
                    name="city"
                    type="text"
                    className="form-input"
                    placeholder="e.g. Pune"
                    value={draft.city}
                    onChange={handleChange}
                    autoComplete="off"
                />
            </div>

            <div className="form-field">
        <span className="form-field__legend" id="rent-label">
          Monthly rent (&#8377;)
        </span>
                <div className="filters__price-row" role="group" aria-labelledby="rent-label">
                    <input
                        name="minRent"
                        type="number"
                        min="0"
                        inputMode="numeric"
                        className="form-input"
                        placeholder="Min"
                        aria-label="Minimum monthly rent"
                        value={draft.minRent}
                        onChange={handleChange}
                    />
                    <input
                        name="maxRent"
                        type="number"
                        min="0"
                        inputMode="numeric"
                        className="form-input"
                        placeholder="Max"
                        aria-label="Maximum monthly rent"
                        value={draft.maxRent}
                        onChange={handleChange}
                    />
                </div>
            </div>

            <div className="form-field">
                <label htmlFor="filter-gender">Gender preference</label>
                <select
                    id="filter-gender"
                    name="genderPreference"
                    className="form-input"
                    value={draft.genderPreference}
                    onChange={handleChange}
                >
                    <option value="">Any</option>
                    {GENDER_OPTIONS.map((option) => (
                        <option key={option.value} value={option.value}>
                            {option.label}
                        </option>
                    ))}
                </select>
            </div>

            {error && (
                <p className="form-error" role="alert">
                    {error}
                </p>
            )}

            <div className="filters__actions">
                <button type="submit" className="btn btn-primary">
                    Apply filters
                </button>
                <button type="button" className="btn btn-outline" onClick={onReset}>
                    Clear
                </button>
            </div>
        </form>
    );
}

export default HostelFilters;