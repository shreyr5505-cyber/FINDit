function StatusMessage({ title, children, action, variant = 'neutral' }) {
    const role = variant === 'error' ? 'alert' : 'status';

    return (
        <div className={`status-message status-message--${variant}`} role={role}>
            <h2 className="status-message__title">{title}</h2>
            {children && <p>{children}</p>}
            {action}
        </div>
    );
}

export default StatusMessage;