const LABELS = {
    PENDING: 'Pending',
    CONFIRMED: 'Confirmed',
    REJECTED: 'Rejected',
    CANCELLED: 'Cancelled',
};

function StatusBadge({ status }) {
    return (
        <span className={`status-badge status-badge--${String(status).toLowerCase()}`}>
            {LABELS[status] ?? status}
        </span>
    );
}

export default StatusBadge;
