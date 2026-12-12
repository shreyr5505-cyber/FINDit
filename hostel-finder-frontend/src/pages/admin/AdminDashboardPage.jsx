import { useCallback } from 'react';
import { getAdminTest } from '../../api/adminApi.js';
import useAuth from '../../auth/useAuth.js';
import useResource from '../../hooks/useResource.js';
import Notice from '../../components/common/Notice.jsx';
import StatusMessage from '../../components/common/StatusMessage.jsx';

// The backend has one admin endpoint so far: it confirms that the caller is an administrator.
function AdminDashboardPage() {
    const { user } = useAuth();
    const load = useCallback((signal) => getAdminTest(signal), []);
    const { status, data, error, reload } = useResource('admin-test', load);

    return (
        <section>
            <div className="page-header">
                <h1>Admin</h1>
                <p>
                    Signed in as {user.fullName} ({user.email}).
                </p>
            </div>

            {status === 'loading' && <StatusMessage title="Checking admin access…" />}

            {status === 'error' && (
                <StatusMessage
                    variant="error"
                    title="Admin access could not be confirmed"
                    action={
                        <button type="button" className="btn btn-primary" onClick={reload}>
                            Try again
                        </button>
                    }
                >
                    {error}
                </StatusMessage>
            )}

            {(status === 'success' || status === 'refreshing') && (
                <Notice variant="success">{data || 'Admin access confirmed.'}</Notice>
            )}
        </section>
    );
}

export default AdminDashboardPage;
