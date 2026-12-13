import { useCallback } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { getHostelById } from '../api/hostelApi.js';
import useAuth from '../auth/useAuth.js';
import useResource from '../hooks/useResource.js';
import BookingRequestForm from '../components/booking/BookingRequestForm.jsx';
import Notice from '../components/common/Notice.jsx';
import StatusMessage from '../components/common/StatusMessage.jsx';
import FavoriteButton from '../components/hostel/FavoriteButton.jsx';
import HostelDetails from '../components/hostel/HostelDetails.jsx';
import ReviewSection from '../components/review/ReviewSection.jsx';

// What the visitor can do on this page depends on who they are.
function HostelActions({ hostel }) {
    const { isAuthenticated, user } = useAuth();
    const location = useLocation();

    if (!isAuthenticated) {
        return (
            <Notice
                variant="info"
                action={
                    <Link to="/login" state={{ from: location }} className="btn btn-primary">
                        Log in
                    </Link>
                }
            >
                Log in as a student to request a booking or save this hostel.
            </Notice>
        );
    }

    if (user.role === 'STUDENT') {
        return (
            <>
                <FavoriteButton hostelId={hostel.id} />
                <BookingRequestForm hostel={hostel} />
            </>
        );
    }

    if (user.role === 'OWNER') {
        return (
            <Notice
                variant="info"
                action={
                    <Link to="/owner" className="btn btn-outline">
                        Owner dashboard
                    </Link>
                }
            >
                Booking requests are made by students. Manage your hostels and requests from your dashboard.
            </Notice>
        );
    }

    return <Notice variant="info">Booking requests are made by students.</Notice>;
}

function HostelDetailPage() {
    const { hostelId } = useParams();
    const load = useCallback((signal) => getHostelById(hostelId, signal), [hostelId]);
    const { status, data: hostel, error, errorStatus, reload } = useResource(`hostel-${hostelId}`, load);

    if (status === 'loading') {
        return <StatusMessage title="Loading hostel…" />;
    }

    if (status === 'error') {
        const notFound = errorStatus === 404;
        return (
            <StatusMessage
                variant="error"
                title={notFound ? 'Hostel not found' : 'Could not load this hostel'}
                action={
                    notFound ? (
                        <Link to="/hostels" className="btn btn-primary">
                            Browse hostels
                        </Link>
                    ) : (
                        <button type="button" className="btn btn-primary" onClick={reload}>
                            Try again
                        </button>
                    )
                }
            >
                {notFound ? 'This hostel does not exist or has been removed.' : error}
            </StatusMessage>
        );
    }

    return (
        <section>
            <p>
                <Link to="/hostels">&larr; Back to hostels</Link>
            </p>

            <div className="detail-layout">
                <div className="detail-layout__main">
                    <HostelDetails hostel={hostel} />
                    <ReviewSection hostelId={hostel.id} />
                </div>

                <aside className="detail-layout__side" aria-label="Actions">
                    <div className="panel">
                        <HostelActions hostel={hostel} />
                    </div>
                </aside>
            </div>
        </section>
    );
}

export default HostelDetailPage;
