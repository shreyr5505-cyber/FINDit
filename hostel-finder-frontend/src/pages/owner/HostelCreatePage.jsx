import { useNavigate } from 'react-router-dom';
import { createHostel } from '../../api/hostelApi.js';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import { EMPTY_HOSTEL_VALUES } from '../../utils/hostelForm.js';
import HostelForm from '../../components/owner/HostelForm.jsx';

function HostelCreatePage() {
    const navigate = useNavigate();
    const { busy, error, run } = useAsyncAction();

    const handleSubmit = async (values) => {
        const outcome = await run(() => createHostel(values));
        if (outcome.ok) {
            navigate('/owner', { state: { notice: `"${outcome.result.name}" was added.` } });
        }
    };

    return (
        <section>
            <div className="page-header">
                <h1>Add a hostel</h1>
                <p>New hostels start with every room available.</p>
            </div>
            <HostelForm
                initialValues={EMPTY_HOSTEL_VALUES}
                submitLabel="Add hostel"
                busy={busy}
                error={error}
                onSubmit={handleSubmit}
            />
        </section>
    );
}

export default HostelCreatePage;
