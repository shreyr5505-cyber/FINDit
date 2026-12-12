import { useCallback } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { getMyHostels, updateHostel } from '../../api/hostelApi.js';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import useResource from '../../hooks/useResource.js';
import { hostelToFormValues } from '../../utils/hostelForm.js';
import StatusMessage from '../../components/common/StatusMessage.jsx';
import HostelForm from '../../components/owner/HostelForm.jsx';

function HostelEditPage() {
    const { hostelId } = useParams();
    const navigate = useNavigate();
    const { busy, error, run } = useAsyncAction();

    // Owners can only edit their own hostels, so look the hostel up among theirs.
    const load = useCallback((signal) => getMyHostels(signal), []);
    const { status, data, error: loadError, reload } = useResource('owner-hostels', load);

    if (status === 'loading') return <StatusMessage title="Loading hostel…" />;

    if (status === 'error') {
        return (
            <StatusMessage
                variant="error"
                title="Could not load this hostel"
                action={
                    <button type="button" className="btn btn-primary" onClick={reload}>
                        Try again
                    </button>
                }
            >
                {loadError}
            </StatusMessage>
        );
    }

    const hostel = data.find((item) => String(item.id) === hostelId);

    if (!hostel) {
        return (
            <StatusMessage
                variant="error"
                title="Hostel not found"
                action={
                    <Link to="/owner" className="btn btn-primary">
                        Back to dashboard
                    </Link>
                }
            >
                You can only edit hostels that you own.
            </StatusMessage>
        );
    }

    const handleSubmit = async (values) => {
        const outcome = await run(() => updateHostel(hostel.id, values));
        if (outcome.ok) {
            navigate('/owner', { state: { notice: `"${outcome.result.name}" was updated.` } });
        }
    };

    return (
        <section>
            <div className="page-header">
                <h1>Edit hostel</h1>
                <p>
                    {hostel.availableRooms} of {hostel.totalRooms} rooms are available now.
                </p>
            </div>
            <HostelForm
                initialValues={hostelToFormValues(hostel)}
                submitLabel="Save changes"
                busy={busy}
                error={error}
                hint="Available rooms are worked out for you from this number and the confirmed bookings. It cannot be lower than the rooms already booked."
                onSubmit={handleSubmit}
            />
        </section>
    );
}

export default HostelEditPage;
