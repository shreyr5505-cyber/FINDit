import { useState } from 'react';
import { deleteReview, updateReview } from '../../api/reviewApi.js';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import { formatDate } from '../../utils/format.js';
import ConfirmDialog from '../common/ConfirmDialog.jsx';
import RatingStars from './RatingStars.jsx';
import ReviewForm from './ReviewForm.jsx';

// One review. Its author also gets Edit and Delete.
function ReviewItem({ review, isOwn, onChanged }) {
    const [editing, setEditing] = useState(false);
    const [confirmingDelete, setConfirmingDelete] = useState(false);
    const removal = useAsyncAction();

    const wasEdited = review.updatedAt && review.updatedAt !== review.createdAt;

    const handleDelete = async () => {
        const outcome = await removal.run(() => deleteReview(review.id));
        if (outcome.ok) {
            setConfirmingDelete(false);
            onChanged();
        }
    };

    if (editing) {
        return (
            <li className="review">
                <ReviewForm
                    idPrefix={`review-${review.id}`}
                    initial={review}
                    submitLabel="Save changes"
                    onSubmit={(values) => updateReview(review.id, values)}
                    onSaved={() => {
                        setEditing(false);
                        onChanged();
                    }}
                    onCancel={() => setEditing(false)}
                />
            </li>
        );
    }

    return (
        <li className="review">
            <div className="review__header">
                <strong>{review.reviewerName || 'A student'}</strong>
                <RatingStars rating={review.rating} />
            </div>
            <p className="review__meta">
                {formatDate(review.createdAt)}
                {wasEdited && ' (edited)'}
            </p>
            <p className="review__comment">{review.comment}</p>

            {isOwn && (
                <div className="form-actions">
                    <button type="button" className="btn btn-outline" onClick={() => setEditing(true)}>
                        Edit
                    </button>
                    <button
                        type="button"
                        className="btn btn-outline btn-danger-outline"
                        onClick={() => {
                            removal.reset();
                            setConfirmingDelete(true);
                        }}
                    >
                        Delete
                    </button>
                </div>
            )}

            <ConfirmDialog
                open={confirmingDelete}
                title="Delete your review?"
                confirmLabel="Delete review"
                danger
                busy={removal.busy}
                error={removal.error}
                onConfirm={handleDelete}
                onCancel={() => setConfirmingDelete(false)}
            >
                This cannot be undone.
            </ConfirmDialog>
        </li>
    );
}

export default ReviewItem;
