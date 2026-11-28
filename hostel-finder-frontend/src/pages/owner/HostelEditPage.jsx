import { useParams } from 'react-router-dom';
import PagePlaceholder from '../../components/common/PagePlaceholder.jsx';

function HostelEditPage() {
    const { hostelId } = useParams();

    return (
        <PagePlaceholder
            title="Edit Hostel"
            description={`Hostel ID: ${hostelId}`}
            route="/owner/hostels/:hostelId/edit"
        />
    );
}

export default HostelEditPage;