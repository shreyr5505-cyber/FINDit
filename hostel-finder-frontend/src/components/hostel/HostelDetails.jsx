import { formatRent, genderLabel } from '../../utils/format.js';

function HostelDetails({ hostel }) {
    const {
        name,
        address,
        city,
        rentPerMonth,
        genderPreference,
        amenities,
        availableRooms,
        totalRooms,
        description,
        contactName,
        contactPhone,
        contactEmail,
        ownerName,
    } = hostel;

    const location = [address, city].filter(Boolean).join(', ');
    const hasRoomInfo = availableRooms != null && totalRooms != null;
    const isFull = hasRoomInfo && availableRooms === 0;

    return (
        <article className="detail">
            <header className="detail__header">
                <div>
                    <h1>{name}</h1>
                    {location && <p className="detail__location">{location}</p>}
                </div>
                {genderPreference && <span className="badge">{genderLabel(genderPreference)}</span>}
            </header>

            <dl className="detail__facts">
                <div>
                    <dt>Rent</dt>
                    <dd className="detail__price">{formatRent(rentPerMonth)}</dd>
                </div>
                {hasRoomInfo && (
                    <div>
                        <dt>Rooms</dt>
                        <dd className={isFull ? 'detail__rooms detail__rooms--full' : 'detail__rooms'}>
                            {isFull
                                ? `No rooms available (${totalRooms} total)`
                                : `${availableRooms} of ${totalRooms} available`}
                        </dd>
                    </div>
                )}
                {ownerName && (
                    <div>
                        <dt>Listed by</dt>
                        <dd>{ownerName}</dd>
                    </div>
                )}
            </dl>

            {description && (
                <section aria-labelledby="detail-about">
                    <h2 id="detail-about">About this hostel</h2>
                    <p className="detail__description">{description}</p>
                </section>
            )}

            {amenities.length > 0 && (
                <section aria-labelledby="detail-amenities">
                    <h2 id="detail-amenities">Amenities</h2>
                    <ul className="tag-list">
                        {amenities.map((amenity) => (
                            <li key={amenity}>{amenity}</li>
                        ))}
                    </ul>
                </section>
            )}

            <section aria-labelledby="detail-contact">
                <h2 id="detail-contact">Contact</h2>
                <ul className="detail__contact">
                    {contactName && <li>{contactName}</li>}
                    {contactPhone && (
                        <li>
                            <a href={`tel:${contactPhone.replace(/\s+/g, '')}`}>{contactPhone}</a>
                        </li>
                    )}
                    {contactEmail && (
                        <li>
                            <a href={`mailto:${contactEmail}`}>{contactEmail}</a>
                        </li>
                    )}
                </ul>
            </section>
        </article>
    );
}

export default HostelDetails;
