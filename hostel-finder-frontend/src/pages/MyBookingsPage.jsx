import { useCallback } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getMyBookings } from '../api/bookingApi.js';
import useResource from '../hooks/useResource.js';
import StudentBookingCard from '../components/booking/StudentBookingCard.jsx';
import Pagination from '../components/common/Pagination.jsx';
import StatusMessage from '../components/common/StatusMessage.jsx';

function MyBookingsPage() {
    const [searchParams, setSearchParams] = useSearchParams();
    const page = Math.max(1, Number(searchParams.get('page')) || 1);

    const load = useCallback((signal) => getMyBookings({ page }, signal), [page]);
    const { status, data, error, reload } = useResource(`my-bookings-${page}`, load);

    const changePage = (nextPage) => {
        setSearchParams(nextPage === 1 ? {} : { page: String(nextPage) });
        window.scrollTo({ top: 0 });
    };

    const renderContent = () => {
        if (status === 'loading') return <StatusMessage title="Loading your bookings…" />;

        if (status === 'error') {
            return (
                <StatusMessage
                    variant="error"
                    title="Could not load your bookings"
                    action={
                        <button type="button" className="btn btn-primary" onClick={reload}>
                            Try again
                        </button>
                    }
                >
                    {error}
                </StatusMessage>
            );
        }

        if (data.items.length === 0) {
            return (
                <StatusMessage
                    title="No booking requests yet"
                    action={
                        <Link to="/hostels" className="btn btn-primary">
                            Find hostels
                        </Link>
                    }
                >
                    When you request a place in a hostel, it will show up here.
                </StatusMessage>
            );
        }

        return (
            <>
                <p className="results-toolbar__count" aria-live="polite">
                    {data.totalElements} {data.totalElements === 1 ? 'booking' : 'bookings'}
                </p>
                <div className="booking-list">
                    {data.items.map((booking) => (
                        <StudentBookingCard key={booking.id} booking={booking} onChanged={reload} />
                    ))}
                </div>
                <Pagination page={page} totalPages={data.totalPages} onPageChange={changePage} />
            </>
        );
    };

    return (
        <section>
            <div className="page-header">
                <h1>My Bookings</h1>
                <p>Your booking requests and what the hostel owners decided.</p>
            </div>
            {renderContent()}
        </section>
    );
}

export default MyBookingsPage;
