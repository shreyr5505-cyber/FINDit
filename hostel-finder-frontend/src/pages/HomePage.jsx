import { Link } from 'react-router-dom';
import HostelSearchForm from '../components/hostel/HostelSearchForm.jsx';

const compareItems = [
    'Monthly rent and what it includes',
    'Distance from your college or campus',
    'Room types: single, double or shared',
    'Facilities such as Wi-Fi, laundry and meals',
    'Reviews from students who have stayed',
];

const steps = [
    {
        title: 'Search near your campus',
        text: 'Enter the city where you plan to study to see the hostels available there.',
    },
    {
        title: 'Compare your options',
        text: 'Check rent, room types, facilities and reviews side by side before you decide.',
    },
    {
        title: 'Contact and decide',
        text: 'Save the hostels you like, then get in touch with the owner directly.',
    },
];

function HomePage() {
    return (
        <>
            <section className="home-hero" aria-labelledby="home-title">
                <div className="home-hero__main">
                    <p className="eyebrow">Student accommodation</p>
                    <h1 id="home-title" className="home-hero__title">
                        Find a hostel that fits student life
                    </h1>
                    <p className="home-hero__lead">
                        FINDit helps students look up hostels near their college, compare the details that
                        matter and read honest reviews before booking.
                    </p>

                    <HostelSearchForm />

                    <p className="home-hero__browse">
                        Not sure where to start? <Link to="/hostels">Browse all hostels</Link>
                    </p>
                </div>

                <aside className="home-hero__panel" aria-labelledby="compare-title">
                    <h2 id="compare-title" className="home-hero__panel-title">
                        Compare at a glance
                    </h2>
                    <ul className="check-list">
                        {compareItems.map((item) => (
                            <li key={item}>{item}</li>
                        ))}
                    </ul>
                </aside>
            </section>

            <section className="home-section" aria-labelledby="how-title">
                <h2 id="how-title">How FINDit works</h2>
                <ol className="steps">
                    {steps.map((step, index) => (
                        <li key={step.title} className="steps__item">
              <span className="steps__number" aria-hidden="true">
                {index + 1}
              </span>
                            <h3>{step.title}</h3>
                            <p>{step.text}</p>
                        </li>
                    ))}
                </ol>
            </section>

            <section className="home-section" aria-labelledby="why-title">
                <h2 id="why-title">Made for students, useful for owners</h2>
                <div className="info-grid">
                    <article className="info-card">
                        <h3>For students</h3>
                        <p>
                            Stop jumping between listings, forums and phone calls. See the key details for each
                            hostel in one place and keep a shortlist of your favourites.
                        </p>
                    </article>
                    <article className="info-card">
                        <h3>For hostel owners</h3>
                        <p>
                            List your property, describe your rooms and facilities, and reach students who are
                            looking for a place near your location.
                        </p>
                    </article>
                </div>
            </section>

            <section className="home-cta" aria-labelledby="cta-title">
                <div>
                    <h2 id="cta-title">Own or manage a hostel?</h2>
                    <p>Create an owner account to list your property on FINDit.</p>
                </div>
                <Link to="/register" className="btn btn-light">
                    Register as an owner
                </Link>
            </section>
        </>
    );
}

export default HomePage;