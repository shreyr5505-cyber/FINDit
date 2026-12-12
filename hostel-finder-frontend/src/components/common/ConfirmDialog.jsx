import { useEffect, useId, useRef } from 'react';

// A modal confirmation built on the browser's <dialog>, so focus handling and Escape work natively.
// `children` is optional extra content (for example a reason field). While `busy`, it cannot be dismissed.
function ConfirmDialog({
    open,
    title,
    children,
    confirmLabel = 'Confirm',
    cancelLabel = 'Cancel',
    danger = false,
    busy = false,
    error = '',
    onConfirm,
    onCancel,
}) {
    const dialogRef = useRef(null);
    const titleId = useId();

    useEffect(() => {
        const dialog = dialogRef.current;
        if (!dialog) return;
        if (open && !dialog.open) dialog.showModal();
        if (!open && dialog.open) dialog.close();
    }, [open]);

    const handleCancel = (event) => {
        event.preventDefault(); // we close it by changing `open`, not the browser
        if (!busy) onCancel();
    };

    return (
        <dialog ref={dialogRef} className="dialog" aria-labelledby={titleId} onCancel={handleCancel}>
            {open && (
                <form
                    onSubmit={(event) => {
                        event.preventDefault();
                        if (!busy) onConfirm();
                    }}
                >
                    <h2 id={titleId} className="dialog__title">
                        {title}
                    </h2>
                    <div className="dialog__body">{children}</div>
                    {error && (
                        <p className="form-error" role="alert">
                            {error}
                        </p>
                    )}
                    <div className="dialog__actions">
                        <button type="button" className="btn btn-outline" onClick={onCancel} disabled={busy}>
                            {cancelLabel}
                        </button>
                        <button
                            type="submit"
                            className={`btn ${danger ? 'btn-danger' : 'btn-primary'}`}
                            disabled={busy}
                        >
                            {busy ? 'Please wait…' : confirmLabel}
                        </button>
                    </div>
                </form>
            )}
        </dialog>
    );
}

export default ConfirmDialog;
