import { useState } from 'react';
import { acceptBooking, rejectBooking } from '../../api/bookingApi.js';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import BookingSummary from '../booking/BookingSummary.jsx';
import ConfirmDialog from '../common/ConfirmDialog.jsx';
import FormField from '../common/FormField.jsx';
import Notice from '../common/Notice.jsx';

const MAX_REASON = 255;

// One booking request for an owner. PENDING requests can be accepted or rejected.
function OwnerBookingCard({ booking, onChanged }) {
    const [rejecting, setRejecting] = useState(false);
    const [reason, setReason] = useState('');
    const acceptAction = useAsyncAction();
    const rejectAction = useAsyncAction();

    const handleAccept = async () => {
        const outcome = await acceptAction.run(() => acceptBooking(booking.id));
        if (outcome.ok) onChanged();
    };

    const openReject = () => {
        rejectAction.reset();
        setReason('');
        setRejecting(true);
    };

    const handleReject = async () => {
        if (reason.length > MAX_REASON) return;
        const outcome = await rejectAction.run(() => rejectBooking(booking.id, reason));
        if (outcome.ok) {
            setRejecting(false);
            onChanged();
        }
    };

    return (
        <article className="booking-card">
            <BookingSummary booking={booking} showStudent />

            {booking.status === 'PENDING' && (
                <div className="form-actions">
                    <button
                        type="button"
                        className="btn btn-primary"
                        onClick={handleAccept}
                        disabled={acceptAction.busy}
                    >
                        {acceptAction.busy ? 'Accepting…' : 'Accept'}
                    </button>
                    <button
                        type="button"
                        className="btn btn-outline btn-danger-outline"
                        onClick={openReject}
                        disabled={acceptAction.busy}
                    >
                        Reject
                    </button>
                </div>
            )}

            {acceptAction.error && (
                <Notice variant="error">
                    {acceptAction.errorStatus === 409
                        ? `${acceptAction.error} The request is still pending.`
                        : acceptAction.error}
                </Notice>
            )}

            <ConfirmDialog
                open={rejecting}
                title="Reject this request?"
                confirmLabel="Reject request"
                danger
                busy={rejectAction.busy}
                error={rejectAction.error}
                onConfirm={handleReject}
                onCancel={() => setRejecting(false)}
            >
                <p>
                    The student will see that their request for {booking.hostelName} was rejected.
                </p>
                <FormField
                    id={`reject-reason-${booking.id}`}
                    as="textarea"
                    rows={3}
                    maxLength={MAX_REASON}
                    label="Reason (optional)"
                    hint={`${reason.length} / ${MAX_REASON}`}
                    value={reason}
                    onChange={(event) => setReason(event.target.value)}
                    error={rejectAction.fieldErrors.reason}
                />
            </ConfirmDialog>
        </article>
    );
}

export default OwnerBookingCard;
