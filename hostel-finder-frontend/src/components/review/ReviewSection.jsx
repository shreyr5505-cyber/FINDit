import { useCallback } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { createReview, getReviews } from '../../api/reviewApi.js';
import useAuth from '../../auth/useAuth.js';
import useResource from '../../hooks/useResource.js';
import Notice from '../common/Notice.jsx';
import StatusMessage from '../common/StatusMessage.jsx';
import RatingStars from './RatingStars.jsx';
import ReviewForm from './ReviewForm.jsx';
import ReviewItem from './ReviewItem.jsx';

function byNewest(a, b) {
    return String(b.createdAt).localeCompare(String(a.createdAt));
}

function ReviewSection({ hostelId }) {
    const { user, isAuthenticated } = useAuth();
    const location = useLocation();

    const load = useCallback((signal) => getReviews(hostelId, signal), [hostelId]);
    const { status, data, error, reload } = useResource(`reviews-${hostelId}`, load);

    const reviews = data ? [...data].sort(byNewest) : [];
    const average = reviews.length
        ? reviews.reduce((total, review) => total + review.rating, 0) / reviews.length
        : 0;
    const ownReview = isAuthenticated ? reviews.find((review) => review.userId === user.id) : null;

    const renderList = () => {
        if (status === 'loading') return <StatusMessage title="Loading reviews…" />;

        if (status === 'error') {
            return (
                <StatusMessage
                    variant="error"
                    title="Could not load reviews"
                    action={
                        <button type="button" className="btn btn-primary" onClick={reload}>
                            Try again
                        </button>
                    }
                >
                    {error}
                </StatusMessage>
            );
        }

        if (reviews.length === 0) {
            return <p className="muted">No reviews yet. Be the first to share your experience.</p>;
        }

        return (
            <ul className="review-list">
                {reviews.map((review) => (
                    <ReviewItem
                        key={review.id}
                        review={review}
                        isOwn={isAuthenticated && review.userId === user.id}
                        onChanged={reload}
                    />
                ))}
            </ul>
        );
    };

    return (
        <section aria-labelledby="reviews-title" className="reviews">
            <h2 id="reviews-title">Reviews</h2>

            {reviews.length > 0 && (
                <p className="reviews__summary">
                    <RatingStars rating={average} /> {average.toFixed(1)} from {reviews.length}{' '}
                    {reviews.length === 1 ? 'review' : 'reviews'}
                </p>
            )}

            {renderList()}

            {!isAuthenticated && (
                <Notice
                    variant="info"
                    action={
                        <Link to="/login" state={{ from: location }} className="btn btn-outline">
                            Log in to review
                        </Link>
                    }
                >
                    Log in to share your experience of this hostel.
                </Notice>
            )}

            {isAuthenticated && status !== 'loading' && status !== 'error' && !ownReview && (
                <div className="review-new">
                    <h3>Write a review</h3>
                    <ReviewForm
                        idPrefix="review-new"
                        submitLabel="Post review"
                        onSubmit={(values) => createReview(hostelId, values)}
                        onSaved={reload}
                    />
                </div>
            )}
        </section>
    );
}

export default ReviewSection;
