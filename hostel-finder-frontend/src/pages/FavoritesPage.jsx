import { useCallback } from 'react';
import { Link } from 'react-router-dom';
import { getMyFavorites, removeFavorite } from '../api/favoriteApi.js';
import useAsyncAction from '../hooks/useAsyncAction.js';
import useResource from '../hooks/useResource.js';
import Notice from '../components/common/Notice.jsx';
import StatusMessage from '../components/common/StatusMessage.jsx';
import HostelCard from '../components/hostel/HostelCard.jsx';

function FavoriteItem({ favorite, onRemoved }) {
    const { busy, error, run } = useAsyncAction();

    const handleRemove = async () => {
        const outcome = await run(() => removeFavorite(favorite.hostel.id));
        if (outcome.ok) onRemoved();
    };

    return (
        <div className="favorite-item">
            <HostelCard hostel={favorite.hostel} />
            <button
                type="button"
                className="btn btn-outline btn-danger-outline btn-block"
                onClick={handleRemove}
                disabled={busy}
            >
                {busy ? 'Removing…' : 'Remove from favorites'}
            </button>
            {error && <Notice variant="error">{error}</Notice>}
        </div>
    );
}

function FavoritesPage() {
    const load = useCallback((signal) => getMyFavorites(signal), []);
    const { status, data, error, reload } = useResource('favorites', load);

    const renderContent = () => {
        if (status === 'loading') return <StatusMessage title="Loading your favorites…" />;

        if (status === 'error') {
            return (
                <StatusMessage
                    variant="error"
                    title="Could not load your favorites"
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

        if (data.length === 0) {
            return (
                <StatusMessage
                    title="No favorites yet"
                    action={
                        <Link to="/hostels" className="btn btn-primary">
                            Find hostels
                        </Link>
                    }
                >
                    Save hostels you like and they will be listed here.
                </StatusMessage>
            );
        }

        return (
            <div className="hostel-grid">
                {data.map((favorite) => (
                    <FavoriteItem key={favorite.favoriteId} favorite={favorite} onRemoved={reload} />
                ))}
            </div>
        );
    };

    return (
        <section>
            <div className="page-header">
                <h1>Favorites</h1>
                <p>Hostels you have saved.</p>
            </div>
            {renderContent()}
        </section>
    );
}

export default FavoritesPage;
