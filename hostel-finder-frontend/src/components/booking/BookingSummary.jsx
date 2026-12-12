import { Link } from 'react-router-dom';
import { formatDate, formatRent } from '../../utils/format.js';
import StatusBadge from '../common/StatusBadge.jsx';

const DECISION_LABELS = {
    CONFIRMED: 'Confirmed on',
    REJECTED: 'Rejected on',
    CANCELLED: 'Cancelled on',
};

// The part of a booking card that students and owners both see.
function BookingSummary({ booking, showStudent = false }) {
    // Cancelling has no owner decision time, so the last update time is when it happened.
    const decisionDate = booking.status === 'CANCELLED' ? booking.updatedAt : booking.decidedAt;

    return (
        <>
            <div className="booking-card__header">
                <h3 className="booking-card__title">
                    <Link to={`/hostels/${booking.hostelId}`}>{booking.hostelName}</Link>
                </h3>
                <StatusBadge status={booking.status} />
            </div>

            <p className="booking-card__location">{booking.hostelCity}</p>

            <dl className="booking-card__facts">
                <div>
                    <dt>Rent</dt>
                    <dd>{formatRent(booking.rentPerMonth)}</dd>
                </div>
                {showStudent && (
                    <div>
                        <dt>Student</dt>
                        <dd>{booking.studentEmail}</dd>
                    </div>
                )}
                <div>
                    <dt>Requested</dt>
                    <dd>{formatDate(booking.createdAt)}</dd>
                </div>
                {decisionDate && DECISION_LABELS[booking.status] && (
                    <div>
                        <dt>{DECISION_LABELS[booking.status]}</dt>
                        <dd>{formatDate(decisionDate)}</dd>
                    </div>
                )}
            </dl>

            {booking.notes && (
                <p className="booking-card__note">
                    <strong>Note:</strong> {booking.notes}
                </p>
            )}
            {booking.rejectReason && (
                <p className="booking-card__note">
                    <strong>Reason given:</strong> {booking.rejectReason}
                </p>
            )}
        </>
    );
}

export default BookingSummary;
