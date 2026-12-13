import { Link } from 'react-router-dom';
import { genderLabel } from '../../utils/format.js';
const MAX_AMENITIES = 4;

const rentFormatter = new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
});

function HostelCard({ hostel }) {
    const { id, name, address, city, rentPerMonth, genderPreference, amenities, availableRooms, totalRooms } =
        hostel;

    const location = [address, city].filter(Boolean).join(', ');
    const shownAmenities = amenities.slice(0, MAX_AMENITIES);
    const extraAmenities = amenities.length - shownAmenities.length;
    const hasRoomInfo = availableRooms != null && totalRooms != null;
    const isFull = hasRoomInfo && availableRooms === 0;

    return (
        <article className="hostel-card">
            <div className="hostel-card__header">
                <h3 className="hostel-card__title">
                    <Link to={`/hostels/${id}`}>{name}</Link>
                </h3>
                {genderPreference && (
                    <span className="badge">
            {genderLabel(genderPreference)}
          </span>
                )}
            </div>

            {location && <p className="hostel-card__location">{location}</p>}

            {hasRoomInfo && (
                <p
                    className={`hostel-card__availability${isFull ? ' hostel-card__availability--full' : ''}`}
                >
                    {isFull
                        ? `No rooms available (${totalRooms} total)`
                        : `${availableRooms} of ${totalRooms} rooms available`}
                </p>
            )}

            {shownAmenities.length > 0 && (
                <ul className="tag-list" aria-label="Amenities">
                    {shownAmenities.map((amenity) => (
                        <li key={amenity}>{amenity}</li>
                    ))}
                    {extraAmenities > 0 && <li>+{extraAmenities} more</li>}
                </ul>
            )}

            <div className="hostel-card__footer">
                <p className="hostel-card__price">
                    {rentPerMonth != null ? (
                        <>
                            <strong>{rentFormatter.format(rentPerMonth)}</strong> / month
                        </>
                    ) : (
                        'Rent on request'
                    )}
                </p>
                <Link to={`/hostels/${id}`} className="btn btn-outline">
                    View details
                </Link>
            </div>
        </article>
    );
}

export default HostelCard;