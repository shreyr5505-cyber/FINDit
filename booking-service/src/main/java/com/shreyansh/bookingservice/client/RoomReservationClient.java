package com.shreyansh.bookingservice.client;

import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceInvalidResponseException;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.security.ServiceTokenProvider;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

/**
 * Calls the Hostel Service's internal room endpoints with a service token (never a user token).
 *
 * Reserve and release are idempotent on the Hostel Service side, keyed by (bookingId, attempt),
 * so calling either again after an unclear failure is always safe.
 */
@Component
public class RoomReservationClient {

    /** What the Hostel Service decided for a reserve request. */
    public enum ReserveResult {
        /** A room is held for this booking attempt (newly taken, or already held). */
        RESERVED,
        /** No room is available. */
        NO_ROOMS,
        /** This attempt was already given up and can never take a room. */
        FENCED
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RoomResponse(String result) {
    }

    private static final Logger log = LoggerFactory.getLogger(RoomReservationClient.class);

    private final RestClient restClient;
    private final ServiceTokenProvider tokenProvider;

    public RoomReservationClient(RestClient hostelRestClient, ServiceTokenProvider tokenProvider) {
        this.restClient = hostelRestClient;
        this.tokenProvider = tokenProvider;
    }

    /**
     * Asks for one room.
     *
     * @throws HostelNotFoundException            the hostel no longer exists (404)
     * @throws HostelServiceUnavailableException  timeout, connection failure or 5xx: the outcome is
     *                                            unknown, so the caller must not assume a room was
     *                                            or was not taken
     * @throws HostelServiceInvalidResponseException any other unusable answer, also of unknown outcome
     */
    public ReserveResult reserve(Long hostelId, Long bookingId, int attempt) {
        try {
            RoomResponse response = post("reserve", hostelId, bookingId, attempt);
            String result = (response == null) ? null : response.result();
            if ("RESERVED".equals(result) || "ALREADY_RESERVED".equals(result)) {
                return ReserveResult.RESERVED;
            }
            throw new HostelServiceInvalidResponseException("Unexpected reserve result: " + result);
        } catch (HttpClientErrorException e) {
            return handleReserveRefusal(hostelId, e);
        } catch (HttpServerErrorException e) {
            throw new HostelServiceUnavailableException(
                    "Hostel Service answered HTTP " + e.getStatusCode().value() + " to a room reservation");
        } catch (ResourceAccessException e) {
            log.warn("Hostel Service not reachable while reserving a room: {}", e.getClass().getSimpleName());
            throw new HostelServiceUnavailableException("Hostel Service not reachable", e);
        } catch (RestClientException e) {
            throw new HostelServiceInvalidResponseException("Room reservation response could not be read", e);
        }
    }

    /**
     * Gives back the room held by this booking attempt, or fences the attempt if it holds none.
     * Returns normally on every successful outcome, including "already released" and "hostel is
     * gone" (a deleted hostel has nothing left to release).
     */
    public void release(Long hostelId, Long bookingId, int attempt) {
        try {
            post("release", hostelId, bookingId, attempt);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                log.info("Hostel {} no longer exists; nothing to release for booking {}", hostelId, bookingId);
                return;
            }
            throw new HostelServiceInvalidResponseException(
                    "Hostel Service answered unexpected HTTP " + e.getStatusCode().value() + " to a room release");
        } catch (HttpServerErrorException e) {
            throw new HostelServiceUnavailableException(
                    "Hostel Service answered HTTP " + e.getStatusCode().value() + " to a room release");
        } catch (ResourceAccessException e) {
            log.warn("Hostel Service not reachable while releasing a room: {}", e.getClass().getSimpleName());
            throw new HostelServiceUnavailableException("Hostel Service not reachable", e);
        } catch (RestClientException e) {
            throw new HostelServiceInvalidResponseException("Room release response could not be read", e);
        }
    }

    private RoomResponse post(String action, Long hostelId, Long bookingId, int attempt) {
        return restClient.post()
                .uri("/internal/hostels/{hostelId}/rooms/{action}", hostelId, action)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.issueForHostelService())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(Map.of("bookingId", bookingId, "attempt", attempt))
                .retrieve()
                .body(RoomResponse.class);
    }

    private ReserveResult handleReserveRefusal(Long hostelId, HttpClientErrorException e) {
        int status = e.getStatusCode().value();

        if (status == HttpStatus.NOT_FOUND.value()) {
            throw new HostelNotFoundException(hostelId);
        }
        if (status == HttpStatus.CONFLICT.value()) {
            String result = null;
            try {
                RoomResponse body = e.getResponseBodyAs(RoomResponse.class);
                result = (body == null) ? null : body.result();
            } catch (RuntimeException ignored) {
                // falls through to the invalid-response error below
            }
            if ("NO_ROOMS".equals(result)) {
                return ReserveResult.NO_ROOMS;
            }
            if ("FENCED".equals(result)) {
                return ReserveResult.FENCED;
            }
            throw new HostelServiceInvalidResponseException("Unexpected 409 body from a room reservation");
        }
        throw new HostelServiceInvalidResponseException(
                "Hostel Service answered unexpected HTTP " + status + " to a room reservation");
    }
}
