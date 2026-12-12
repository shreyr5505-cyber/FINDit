import { useCallback } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { getMyHostels } from '../../api/hostelApi.js';
import useResource from '../../hooks/useResource.js';
import Notice from '../../components/common/Notice.jsx';
import StatusMessage from '../../components/common/StatusMessage.jsx';
import OwnerBookingList from '../../components/owner/OwnerBookingList.jsx';
import OwnerHostelCard from '../../components/owner/OwnerHostelCard.jsx';

function OwnerDashboardPage() {
    const location = useLocation();
    const load = useCallback((signal) => getMyHostels(signal), []);
    const hostels = useResource('owner-hostels', load);

    const renderHostels = () => {
        if (hostels.status === 'loading') return <StatusMessage title="Loading your hostels…" />;

        if (hostels.status === 'error') {
            return (
                <StatusMessage
                    variant="error"
                    title="Could not load your hostels"
                    action={
                        <button type="button" className="btn btn-primary" onClick={hostels.reload}>
                            Try again
                        </button>
                    }
                >
                    {hostels.error}
                </StatusMessage>
            );
        }

        if (hostels.data.length === 0) {
            return (
                <StatusMessage
                    title="You have not listed a hostel yet"
                    action={
                        <Link to="/owner/hostels/new" className="btn btn-primary">
                            Add your first hostel
                        </Link>
                    }
                >
                    Students can only find and request hostels that you list.
                </StatusMessage>
            );
        }

        return (
            <div className="booking-list">
                {hostels.data.map((hostel) => (
                    <OwnerHostelCard key={hostel.id} hostel={hostel} onDeleted={hostels.reload} />
                ))}
            </div>
        );
    };

    return (
        <section>
            <div className="page-header">
                <h1>Owner dashboard</h1>
                <p>Answer booking requests and manage your hostels.</p>
            </div>

            {location.state?.notice && <Notice variant="success">{location.state.notice}</Notice>}

            <div className="dashboard">
                <OwnerBookingList onChanged={hostels.reload} />

                <section aria-labelledby="owner-hostels-title">
                    <div className="section-header">
                        <h2 id="owner-hostels-title">My hostels</h2>
                        <Link to="/owner/hostels/new" className="btn btn-primary">
                            Add hostel
                        </Link>
                    </div>
                    {renderHostels()}
                </section>
            </div>
        </section>
    );
}

export default OwnerDashboardPage;
