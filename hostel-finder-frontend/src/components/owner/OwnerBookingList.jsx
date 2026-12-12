import { useCallback, useState } from 'react';
import { BOOKING_STATUSES, getOwnerBookings } from '../../api/bookingApi.js';
import useResource from '../../hooks/useResource.js';
import { formatLabel } from '../../utils/format.js';
import Pagination from '../common/Pagination.jsx';
import StatusMessage from '../common/StatusMessage.jsx';
import OwnerBookingCard from './OwnerBookingCard.jsx';

// Booking requests for the owner's hostels, filtered by status (pending requests by default).
// `onChanged` runs after an accept or reject so the parent can refresh room availability too.
function OwnerBookingList({ onChanged }) {
    const [filter, setFilter] = useState({ status: 'PENDING', page: 1 });

    const load = useCallback(
        (signal) => getOwnerBookings({ status: filter.status, page: filter.page }, signal),
        [filter],
    );
    const { status, data, error, reload } = useResource(`owner-bookings-${filter.status}-${filter.page}`, load);

    const handleChanged = () => {
        reload();
        onChanged();
    };

    const renderContent = () => {
        if (status === 'loading') return <StatusMessage title="Loading booking requests…" />;

        if (status === 'error') {
            return (
                <StatusMessage
                    variant="error"
                    title="Could not load booking requests"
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
                    title={filter.status ? `No ${formatLabel(filter.status).toLowerCase()} requests` : 'No booking requests'}
                >
                    {filter.status === 'PENDING'
                        ? 'New requests from students will appear here.'
                        : 'Nothing matches this filter.'}
                </StatusMessage>
            );
        }

        return (
            <>
                <p className="results-toolbar__count" aria-live="polite">
                    {data.totalElements} {data.totalElements === 1 ? 'request' : 'requests'}
                </p>
                <div className="booking-list">
                    {data.items.map((booking) => (
                        <OwnerBookingCard key={booking.id} booking={booking} onChanged={handleChanged} />
                    ))}
                </div>
                <Pagination
                    page={filter.page}
                    totalPages={data.totalPages}
                    onPageChange={(page) => setFilter((previous) => ({ ...previous, page }))}
                />
            </>
        );
    };

    return (
        <section aria-labelledby="owner-requests-title">
            <div className="section-header">
                <h2 id="owner-requests-title">Booking requests</h2>
                <div className="results-toolbar__sort">
                    <label htmlFor="owner-status-filter">Show</label>
                    <select
                        id="owner-status-filter"
                        className="form-input"
                        value={filter.status}
                        onChange={(event) => setFilter({ status: event.target.value, page: 1 })}
                    >
                        <option value="">All requests</option>
                        {BOOKING_STATUSES.map((value) => (
                            <option key={value} value={value}>
                                {formatLabel(value)}
                            </option>
                        ))}
                    </select>
                </div>
            </div>
            {renderContent()}
        </section>
    );
}

export default OwnerBookingList;
