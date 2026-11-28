import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

function HostelSearchForm() {
    const [city, setCity] = useState('');
    const navigate = useNavigate();

    const handleSubmit = (event) => {
        event.preventDefault();
        const trimmed = city.trim();
        navigate(trimmed ? `/hostels?city=${encodeURIComponent(trimmed)}` : '/hostels');
    };

    return (
        <form className="search-form" role="search" onSubmit={handleSubmit}>
            <label htmlFor="search-city" className="search-form__label">
                Which city are you studying in?
            </label>
            <div className="search-form__row">
                <input
                    id="search-city"
                    name="city"
                    type="text"
                    className="search-form__input"
                    placeholder="Enter a city, e.g. Pune"
                    value={city}
                    onChange={(event) => setCity(event.target.value)}
                    autoComplete="off"
                />
                <button type="submit" className="btn btn-primary search-form__button">
                    Search hostels
                </button>
            </div>
        </form>
    );
}

export default HostelSearchForm;