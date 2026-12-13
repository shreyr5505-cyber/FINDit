import { useState } from 'react';
import { cancelBooking } from '../../api/bookingApi.js';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import ConfirmDialog from '../common/ConfirmDialog.jsx';
import BookingSummary from './BookingSummary.jsx';

const CANCELLABLE = ['PENDING', 'CONFIRMED'];

function StudentBookingCard({ booking, onChanged }) {
    const [confirming, setConfirming] = useState(false);
    const { busy, error, run, reset } = useAsyncAction();

    const handleCancel = async () => {
        const outcome = await run(() => cancelBooking(booking.id));
        if (outcome.ok) {
            setConfirming(false);
            onChanged();
        }
    };

    return (
        <article className="booking-card">
            <BookingSummary booking={booking} />

            {CANCELLABLE.includes(booking.status) && (
                <div className="form-actions">
                    <button
                        type="button"
                        className="btn btn-outline btn-danger-outline"
                        onClick={() => {
                            reset();
                            setConfirming(true);
                        }}
                    >
                        Cancel request
                    </button>
                </div>
            )}

            <ConfirmDialog
                open={confirming}
                title="Cancel this booking?"
                confirmLabel="Yes, cancel it"
                cancelLabel="Keep it"
                danger
                busy={busy}
                error={error}
                onConfirm={handleCancel}
                onCancel={() => setConfirming(false)}
            >
                {booking.status === 'CONFIRMED'
                    ? `Your confirmed place at ${booking.hostelName} will be released for other students.`
                    : `Your request for ${booking.hostelName} will be withdrawn.`}
            </ConfirmDialog>
        </article>
    );
}

export default StudentBookingCard;
