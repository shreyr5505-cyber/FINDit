function RatingStars({ rating }) {
    const value = Math.max(0, Math.min(5, Math.round(rating)));

    return (
        <span className="stars" role="img" aria-label={`${value} out of 5 stars`}>
            {'★'.repeat(value)}
            {'☆'.repeat(5 - value)}
        </span>
    );
}

export default RatingStars;
