import { useState } from 'react';
import { Link } from 'react-router-dom';
import { createBooking } from '../../api/bookingApi.js';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import FormField from '../common/FormField.jsx';
import Notice from '../common/Notice.jsx';

const MAX_NOTES = 500;

// Lets a student ask for a place in this hostel. The request starts as PENDING until the owner decides.
function BookingRequestForm({ hostel }) {
    const [notes, setNotes] = useState('');
    const [clientError, setClientError] = useState('');
    const [created, setCreated] = useState(false);
    const { busy, error, errorStatus, fieldErrors, run } = useAsyncAction();

    const handleSubmit = async (event) => {
        event.preventDefault();

        if (notes.length > MAX_NOTES) {
            setClientError(`Notes can be at most ${MAX_NOTES} characters.`);
            return;
        }
        setClientError('');

        const outcome = await run(() => createBooking({ hostelId: hostel.id, notes }));
        if (outcome.ok) {
            setCreated(true);
            setNotes('');
        }
    };

    if (created) {
        return (
            <div>
                <Notice
                    variant="success"
                    action={
                        <Link to="/my-bookings" className="btn btn-outline">
                            View my bookings
                        </Link>
                    }
                >
                    Your request was sent. The owner will review it; its status shows on My Bookings.
                </Notice>
            </div>
        );
    }

    const hasNoRooms = hostel.availableRooms === 0;
    const notesError = clientError || fieldErrors.notes;

    return (
        <form onSubmit={handleSubmit} noValidate aria-labelledby="booking-form-title">
            <h2 id="booking-form-title">Request a booking</h2>

            {hasNoRooms && (
                <Notice variant="info">
                    No rooms are free right now. You can still send a request, but the owner can only
                    accept it once a room is available.
                </Notice>
            )}

            <FormField
                id="booking-notes"
                as="textarea"
                name="notes"
                label="Note for the owner (optional)"
                rows={4}
                maxLength={MAX_NOTES}
                hint={`${notes.length} / ${MAX_NOTES}`}
                value={notes}
                onChange={(event) => setNotes(event.target.value)}
                error={notesError}
            />

            {error && !fieldErrors.notes && (
                <Notice
                    variant="error"
                    action={
                        errorStatus === 409 ? (
                            <Link to="/my-bookings" className="btn btn-outline">
                                View my bookings
                            </Link>
                        ) : null
                    }
                >
                    {error}
                </Notice>
            )}

            <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
                {busy ? 'Sending request…' : 'Send booking request'}
            </button>
        </form>
    );
}

export default BookingRequestForm;
