// A short inline message: success, error or information.
function Notice({ variant = 'info', children, action }) {
    const role = variant === 'error' ? 'alert' : 'status';

    return (
        <div className={`notice notice--${variant}`} role={role}>
            <p>{children}</p>
            {action}
        </div>
    );
}

export default Notice;
