package com.shreyansh.bookingservice.client;

import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceInvalidResponseException;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls the Hostel Service's public GET /hostels/{id}. No token is sent: that endpoint is public.
 *
 * <p>Outcomes are kept distinct so callers never fabricate data:
 * <ul>
 *   <li>200 with a usable body: the snapshot</li>
 *   <li>404: {@link HostelNotFoundException}</li>
 *   <li>timeout, connection failure, 5xx: {@link HostelServiceUnavailableException}</li>
 *   <li>other 4xx, malformed/incomplete body: {@link HostelServiceInvalidResponseException}</li>
 * </ul>
 */
@Component
public class HostelClient {

    private static final Logger log = LoggerFactory.getLogger(HostelClient.class);

    private final RestClient restClient;

    public HostelClient(RestClient hostelRestClient) {
        this.restClient = hostelRestClient;
    }

    public HostelSummary getHostel(Long hostelId) {
        HostelSummary summary;
        try {
            summary = restClient.get()
                    .uri("/hostels/{id}", hostelId)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .onStatus(status -> status.value() == 404, (request, response) -> {
                        throw new HostelNotFoundException(hostelId);
                    })
                    .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                        throw new HostelServiceUnavailableException(
                                "Hostel Service answered HTTP " + response.getStatusCode().value());
                    })
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                        throw new HostelServiceInvalidResponseException(
                                "Hostel Service answered unexpected HTTP " + response.getStatusCode().value());
                    })
                    .body(HostelSummary.class);
        } catch (ResourceAccessException e) {
            // connection refused, connect/read timeout, I/O failure
            log.warn("Hostel Service not reachable for hostel {}: {}", hostelId, e.getClass().getSimpleName());
            throw new HostelServiceUnavailableException("Hostel Service not reachable", e);
        } catch (RestClientException e) {
            // unreadable or wrongly typed body, unexpected redirect, etc.
            throw new HostelServiceInvalidResponseException("Hostel Service response could not be read", e);
        }

        return validate(hostelId, summary);
    }

    private HostelSummary validate(Long requestedId, HostelSummary summary) {
        if (summary == null
                || summary.id() == null
                || !summary.id().equals(requestedId)
                || isBlank(summary.name())
                || isBlank(summary.city())
                || summary.rentPerMonth() == null
                || summary.rentPerMonth() < 0) {
            throw new HostelServiceInvalidResponseException("Hostel Service response was missing required fields");
        }
        return summary;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
