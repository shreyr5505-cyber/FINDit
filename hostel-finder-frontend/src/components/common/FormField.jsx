// A label, one input/select/textarea, and its hint and error text, wired together for
// screen readers. Pass the control's own props (value, onChange, type, ...) straight through.
function FormField({ id, label, as = 'input', error, hint, required = false, children, ...controlProps }) {
    const Control = as;
    const describedBy =
        [hint ? `${id}-hint` : '', error ? `${id}-error` : ''].filter(Boolean).join(' ') || undefined;

    return (
        <div className="form-field">
            <label htmlFor={id}>
                {label}
                {required && (
                    <span className="form-field__required" aria-hidden="true">
                        {' '}
                        *
                    </span>
                )}
            </label>
            <Control
                id={id}
                className="form-input"
                required={required}
                aria-invalid={error ? 'true' : undefined}
                aria-describedby={describedBy}
                {...controlProps}
            >
                {children}
            </Control>
            {hint && (
                <p id={`${id}-hint`} className="form-field__hint">
                    {hint}
                </p>
            )}
            {error && (
                <p id={`${id}-error`} className="form-error" role="alert">
                    {error}
                </p>
            )}
        </div>
    );
}

export default FormField;
