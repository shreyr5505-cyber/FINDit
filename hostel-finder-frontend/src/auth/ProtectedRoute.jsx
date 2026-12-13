import { Link, Navigate, Outlet, useLocation } from 'react-router-dom';
import StatusMessage from '../components/common/StatusMessage.jsx';
import { homePathFor } from './paths.js';
import useAuth from './useAuth.js';

// Wraps a group of routes. Visitors who are not logged in are sent to the login page and
// brought back here afterwards; logged-in users with the wrong role see an access-denied page.
function ProtectedRoute({ roles }) {
    const { isAuthenticated, user } = useAuth();
    const location = useLocation();

    if (!isAuthenticated) {
        return <Navigate to="/login" replace state={{ from: location }} />;
    }

    if (roles && !roles.includes(user.role)) {
        return (
            <StatusMessage
                variant="error"
                title="Access denied"
                action={
                    <Link to={homePathFor(user.role)} className="btn btn-primary">
                        Go to my page
                    </Link>
                }
            >
                Your account does not have permission to view this page.
            </StatusMessage>
        );
    }

    return <Outlet />;
}

export default ProtectedRoute;
