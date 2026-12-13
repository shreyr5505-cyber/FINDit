import { useState } from 'react';
import { Link } from 'react-router-dom';
import { deleteHostel } from '../../api/hostelApi.js';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import { formatRent, genderLabel } from '../../utils/format.js';
import ConfirmDialog from '../common/ConfirmDialog.jsx';

function OwnerHostelCard({ hostel, onDeleted }) {
    const [confirming, setConfirming] = useState(false);
    const { busy, error, run, reset } = useAsyncAction();

    const handleDelete = async () => {
        const outcome = await run(() => deleteHostel(hostel.id));
        if (outcome.ok) {
            setConfirming(false);
            onDeleted();
        }
    };

    return (
        <article className="booking-card">
            <div className="booking-card__header">
                <h3 className="booking-card__title">
                    <Link to={`/hostels/${hostel.id}`}>{hostel.name}</Link>
                </h3>
                <span className="badge">{genderLabel(hostel.genderPreference)}</span>
            </div>
            <p className="booking-card__location">{[hostel.address, hostel.city].filter(Boolean).join(', ')}</p>

            <dl className="booking-card__facts">
                <div>
                    <dt>Rent</dt>
                    <dd>{formatRent(hostel.rentPerMonth)}</dd>
                </div>
                <div>
                    <dt>Rooms available</dt>
                    <dd>
                        {hostel.availableRooms} of {hostel.totalRooms}
                    </dd>
                </div>
            </dl>

            <div className="form-actions">
                <Link to={`/owner/hostels/${hostel.id}/edit`} className="btn btn-outline">
                    Edit
                </Link>
                <button
                    type="button"
                    className="btn btn-outline btn-danger-outline"
                    onClick={() => {
                        reset();
                        setConfirming(true);
                    }}
                >
                    Delete
                </button>
            </div>

            <ConfirmDialog
                open={confirming}
                title={`Delete ${hostel.name}?`}
                confirmLabel="Delete hostel"
                danger
                busy={busy}
                error={error}
                onConfirm={handleDelete}
                onCancel={() => setConfirming(false)}
            >
                This removes the hostel and its reviews and favorites, and it cannot be undone. If the
                server refuses (for example because students hold confirmed bookings here), the reason is
                shown here and nothing is deleted.
            </ConfirmDialog>
        </article>
    );
}

export default OwnerHostelCard;
