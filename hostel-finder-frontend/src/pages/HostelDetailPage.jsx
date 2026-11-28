import { useParams } from 'react-router-dom';
import PagePlaceholder from '../components/common/PagePlaceholder.jsx';

function HostelDetailPage() {
    const { hostelId } = useParams();

    return (
        <PagePlaceholder
            title="Hostel Details"
            description={`Hostel ID: ${hostelId}`}
            route="/hostels/:hostelId"
        />
    );
}

export default HostelDetailPage;