import { useState } from 'react';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import FormField from '../common/FormField.jsx';
import Notice from '../common/Notice.jsx';

const MAX_COMMENT = 1000;

function validate({ rating, comment }) {
    const errors = {};
    if (!rating) errors.rating = 'Choose a rating from 1 to 5.';
    if (!comment.trim()) errors.comment = 'Write a short comment.';
    else if (comment.length > MAX_COMMENT) errors.comment = `Use at most ${MAX_COMMENT} characters.`;
    return errors;
}

// Used both to write a new review and to edit an existing one.
// `idPrefix` keeps field ids unique when several forms are on the page.
function ReviewForm({ idPrefix, initial, submitLabel, onSubmit, onSaved, onCancel }) {
    const [values, setValues] = useState({
        rating: initial?.rating ? String(initial.rating) : '',
        comment: initial?.comment ?? '',
    });
    const [errors, setErrors] = useState({});
    const { busy, error, run } = useAsyncAction();

    const handleChange = (event) => {
        const { name, value } = event.target;
        setValues((previous) => ({ ...previous, [name]: value }));
    };

    const handleSubmit = async (event) => {
        event.preventDefault();
        const found = validate(values);
        setErrors(found);
        if (Object.keys(found).length > 0) return;

        const outcome = await run(() => onSubmit(values));
        if (outcome.ok) {
            if (!initial) setValues({ rating: '', comment: '' });
            onSaved();
        }
    };

    return (
        <form onSubmit={handleSubmit} noValidate className="review-form">
            <FormField
                id={`${idPrefix}-rating`}
                as="select"
                name="rating"
                label="Rating"
                value={values.rating}
                onChange={handleChange}
                error={errors.rating}
                required
            >
                <option value="">Select…</option>
                {[5, 4, 3, 2, 1].map((stars) => (
                    <option key={stars} value={stars}>
                        {stars} {stars === 1 ? 'star' : 'stars'}
                    </option>
                ))}
            </FormField>

            <FormField
                id={`${idPrefix}-comment`}
                as="textarea"
                name="comment"
                label="Comment"
                rows={4}
                maxLength={MAX_COMMENT}
                value={values.comment}
                onChange={handleChange}
                error={errors.comment}
                required
            />

            {error && <Notice variant="error">{error}</Notice>}

            <div className="form-actions">
                <button type="submit" className="btn btn-primary" disabled={busy}>
                    {busy ? 'Saving…' : submitLabel}
                </button>
                {onCancel && (
                    <button type="button" className="btn btn-outline" onClick={onCancel} disabled={busy}>
                        Cancel
                    </button>
                )}
            </div>
        </form>
    );
}

export default ReviewForm;
