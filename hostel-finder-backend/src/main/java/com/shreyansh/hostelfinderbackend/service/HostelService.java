package com.shreyansh.hostelfinderbackend.service;

import com.shreyansh.hostelfinderbackend.dto.HostelRequest;
import com.shreyansh.hostelfinderbackend.dto.HostelResponse;
import com.shreyansh.hostelfinderbackend.dto.PagedResponse;
import com.shreyansh.hostelfinderbackend.entity.GenderPreference;
import com.shreyansh.hostelfinderbackend.entity.Hostel;
import com.shreyansh.hostelfinderbackend.entity.ReservationStatus;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.exception.BadRequestException;
import com.shreyansh.hostelfinderbackend.exception.ResourceNotFoundException;
import com.shreyansh.hostelfinderbackend.repository.FavoriteRepository;
import com.shreyansh.hostelfinderbackend.repository.HostelRepository;
import com.shreyansh.hostelfinderbackend.repository.ReviewRepository;
import com.shreyansh.hostelfinderbackend.repository.RoomReservationRepository;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HostelService {

    private final HostelRepository   hostelRepository;
    private final ReviewRepository   reviewRepository;
    private final FavoriteRepository favoriteRepository;
    private final UserRepository     userRepository;     // ← added
    private final RoomReservationRepository reservationRepository;
    private final RoomReservationRepository roomReservationRepository;
    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "id", "name", "rentPerMonth", "city", "availableRooms", "totalRooms"
    );

    // ── Create ────────────────────────────────────────────────────────────────

    // ── Changed ───────────────────────────────────────────────────────────────
    // Was: mapToEntity() then hostel.setOwnerEmail(ownerEmail)
    // Now: resolve ownerEmail → User entity, set hostel.setOwner(owner)
    // Mirrors the pattern already used by ReviewService and FavoriteService.
    public HostelResponse createHostel(HostelRequest request, String ownerEmail) {
        User owner = findUserOrThrow(ownerEmail);

        Hostel hostel = mapToEntity(request);
        hostel.setOwner(owner);

        return HostelResponse.from(hostelRepository.save(hostel));
    }

    // ── Read: filtered + paginated + sorted ───────────────────────────────────

    @Transactional
    public PagedResponse<HostelResponse> searchHostels(
            String city,
            Double minRent,
            Double maxRent,
            GenderPreference genderPreference,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        if (!SORTABLE_FIELDS.contains(sortBy)) {
            throw new BadRequestException(
                    "Invalid sortBy field: '" + sortBy + "'. " +
                            "Allowed values: " + SORTABLE_FIELDS);
        }

        Sort.Direction direction = sortDir.equalsIgnoreCase("desc")
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;

        PageRequest pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        Page<Hostel> hostelPage = hostelRepository
                .searchHostels(city, minRent, maxRent, genderPreference, pageable);

        return PagedResponse.of(hostelPage, HostelResponse::from);
    }

    // ── Read: single ──────────────────────────────────────────────────────────

    @Transactional
    public HostelResponse getHostelById(Long id) {
        return HostelResponse.from(findOrThrow(id));
    }

    // ── Read: owner's listings ────────────────────────────────────────────────

    // ── Changed ───────────────────────────────────────────────────────────────
    // Was: hostelRepository.findByOwnerEmail(ownerEmail)
    // Now: hostelRepository.findByOwner_Email(ownerEmail)
    // Method rename in repository to match the new @ManyToOne field name.
    @Transactional
    public List<HostelResponse> getMyHostels(String ownerEmail) {
        return hostelRepository.findByOwner_Email(ownerEmail)
                .stream()
                .map(HostelResponse::from)
                .collect(Collectors.toList());
    }

    // ── Update ────────────────────────────────────────────────────────────────

    @Transactional
    public HostelResponse updateHostel(Long id, HostelRequest request, String ownerEmail) {
        // Lock the hostel row so a room reservation cannot slip in between the count and the update.
        Hostel hostel = hostelRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Hostel not found with id: " + id));
        enforceOwnership(hostel, ownerEmail);

        // Owners set the capacity only; availableRooms is derived from it and the rooms that
        // confirmed bookings hold, and is never taken from the request.
        long reserved = reservationRepository.countByHostelIdAndStatus(id, ReservationStatus.RESERVED);
        if (request.getTotalRooms() < reserved) {
            throw new BadRequestException(
                    "Total rooms (" + request.getTotalRooms() + ") cannot be less than the "
                            + reserved + " room(s) held by confirmed bookings.");
        }

        hostel.setName(request.getName());
        hostel.setDescription(request.getDescription());
        hostel.setAddress(request.getAddress());
        hostel.setCity(request.getCity());
        hostel.setRentPerMonth(request.getRentPerMonth());
        hostel.setGenderPreference(request.getGenderPreference());
        hostel.setAmenities(joinAmenities(request.getAmenities()));
        hostel.setContactName(request.getContactName());
        hostel.setContactPhone(request.getContactPhone());
        hostel.setContactEmail(request.getContactEmail());
        hostel.setTotalRooms(request.getTotalRooms());
        hostel.setAvailableRooms(request.getTotalRooms() - (int) reserved);
        // owner is NOT updated — ownership cannot be transferred via an update call

        return HostelResponse.from(hostelRepository.save(hostel));
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    @Transactional
    public void deleteHostel(Long id, String ownerEmail) {
        Hostel hostel = hostelRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Hostel not found with id: " + id));

        enforceOwnership(hostel, ownerEmail);

        long activeReservations = roomReservationRepository
                .countByHostelIdAndStatus(id, ReservationStatus.RESERVED);

        if (activeReservations > 0) {
            throw new BadRequestException(
                    "Cannot delete hostel while confirmed bookings exist.");
        }

        reviewRepository.deleteByHostelId(id);
        favoriteRepository.deleteByHostelId(id);
        hostelRepository.delete(hostel);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private Hostel findOrThrow(Long id) {
        return hostelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Hostel not found with id: " + id));
    }

    // ── Changed ───────────────────────────────────────────────────────────────
    // Was: hostel.getOwnerEmail().equals(ownerEmail)
    // Now: hostel.getOwner().getEmail().equals(ownerEmail)
    // Navigates the @ManyToOne to read email from the related User entity.
    // Safe inside @Transactional methods where the session remains open.
    private void enforceOwnership(Hostel hostel, String ownerEmail) {
        if (!hostel.getOwner().getEmail().equals(ownerEmail)) {
            throw new BadRequestException(
                    "Access denied: you do not own this hostel.");
        }
    }

    // ── Added ─────────────────────────────────────────────────────────────────
    // Resolves an email string (from JWT/@AuthenticationPrincipal) to a full
    // User entity. Used in createHostel() to set the @ManyToOne owner.
    // Consistent with the same pattern in ReviewService and FavoriteService.
    private User findUserOrThrow(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found: " + email));
    }

    private Hostel mapToEntity(HostelRequest request) {
        Hostel hostel = new Hostel();
        hostel.setName(request.getName());
        hostel.setDescription(request.getDescription());
        hostel.setAddress(request.getAddress());
        hostel.setCity(request.getCity());
        hostel.setRentPerMonth(request.getRentPerMonth());
        hostel.setGenderPreference(request.getGenderPreference());
        hostel.setAmenities(joinAmenities(request.getAmenities()));
        hostel.setContactName(request.getContactName());
        hostel.setContactPhone(request.getContactPhone());
        hostel.setContactEmail(request.getContactEmail());
        hostel.setTotalRooms(request.getTotalRooms());
        // A new hostel has no reservations, so every room is available.
        hostel.setAvailableRooms(request.getTotalRooms());
        // owner is NOT set here — set explicitly in createHostel() after resolution
        return hostel;
    }

    private String joinAmenities(List<String> amenities) {
        if (amenities == null || amenities.isEmpty()) return "";
        return String.join(",", amenities);
    }
}