import { useCallback } from 'react';
import { addFavorite, getMyFavorites, removeFavorite } from '../../api/favoriteApi.js';
import useAsyncAction from '../../hooks/useAsyncAction.js';
import useResource from '../../hooks/useResource.js';
import Notice from '../common/Notice.jsx';

// Adds or removes one hostel from the signed-in student's favorites.
function FavoriteButton({ hostelId }) {
    const load = useCallback((signal) => getMyFavorites(signal), []);
    const favorites = useResource('favorites', load);
    const { busy, error, run } = useAsyncAction();

    const isFavorite = Boolean(favorites.data?.some((favorite) => favorite.hostel.id === hostelId));
    const ready = favorites.status === 'success' || favorites.status === 'refreshing';

    const toggle = async () => {
        const outcome = await run(() => (isFavorite ? removeFavorite(hostelId) : addFavorite(hostelId)));
        if (outcome.ok) favorites.reload();
    };

    return (
        <div>
            <button
                type="button"
                className={`btn ${isFavorite ? 'btn-primary' : 'btn-outline'} btn-block`}
                aria-pressed={isFavorite}
                disabled={!ready || busy}
                onClick={toggle}
            >
                {busy ? 'Saving…' : isFavorite ? 'Saved to favorites' : 'Save to favorites'}
            </button>
            {favorites.status === 'error' && <Notice variant="error">{favorites.error}</Notice>}
            {error && <Notice variant="error">{error}</Notice>}
        </div>
    );
}

export default FavoriteButton;
