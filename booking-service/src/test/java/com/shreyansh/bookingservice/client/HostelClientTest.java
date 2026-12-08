package com.shreyansh.bookingservice.client;

import com.shreyansh.bookingservice.config.HostelClientConfig;
import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceInvalidResponseException;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Exercises the real HostelClient and the real timeout wiring against a controlled local HTTP
 * server that imitates the Hostel Service. Nothing is mocked at the HTTP boundary.
 */
class HostelClientTest {

    // Shaped like the Hostel Service's HostelResponse: extra fields must be ignored.
    private static final String HOSTEL_JSON = """
            {"id": 42, "name": "Sunrise Hostel", "address": "12 MP Nagar", "city": "Bhopal",
             "rentPerMonth": 6500.0, "genderPreference": "CO_ED", "totalRooms": 10, "availableRooms": 3,
             "description": "Near campus", "amenities": ["WIFI", "MESS"],
             "contactName": "Warden", "contactPhone": "9999999999", "contactEmail": "w@example.com",
             "ownerId": 7, "ownerName": "Owner One", "createdAt": "2026-01-01T10:00:00"}
            """;

    private HttpServer server;
    private ExecutorService executor;
    private final AtomicReference<String> lastMethod = new AtomicReference<>();
    private final AtomicReference<String> lastPath = new AtomicReference<>();
    private final AtomicReference<String> lastAuthorization = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        executor = Executors.newCachedThreadPool();
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(executor);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        executor.shutdownNow();
    }

    private HostelClient clientFor(int port, Duration connectTimeout, Duration readTimeout) {
        return new HostelClient(HostelClientConfig.buildRestClient(
                "http://127.0.0.1:" + port, connectTimeout, readTimeout));
    }

    private HostelClient client() {
        return clientFor(server.getAddress().getPort(), Duration.ofMillis(500), Duration.ofMillis(400));
    }

    private void respond(int status, String contentType, String body) {
        server.createContext("/hostels/", exchange -> {
            capture(exchange);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", contentType);
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
    }

    private void capture(HttpExchange exchange) {
        lastMethod.set(exchange.getRequestMethod());
        lastPath.set(exchange.getRequestURI().getPath());
        lastAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
    }

    @Test
    void getHostel_returnsSnapshotFromRealResponseShape() {
        respond(200, "application/json", HOSTEL_JSON);

        HostelSummary summary = client().getHostel(42L);

        assertEquals(42L, summary.id());
        assertEquals("Sunrise Hostel", summary.name());
        assertEquals("Bhopal", summary.city());
        assertEquals(6500.0, summary.rentPerMonth());
        assertEquals("GET", lastMethod.get());
        assertEquals("/hostels/42", lastPath.get());
        assertNull(lastAuthorization.get(), "the public endpoint must be called without credentials");
    }

    @Test
    void getHostel_404_isHostelNotFound() {
        respond(404, "application/json",
                "{\"timestamp\":\"2026-01-01T10:00:00\",\"status\":404,\"error\":\"Not Found\",\"message\":\"x\"}");

        assertThrows(HostelNotFoundException.class, () -> client().getHostel(42L));
    }

    @Test
    void getHostel_5xx_isUnavailable() {
        respond(500, "application/json", "{\"status\":500}");
        assertThrows(HostelServiceUnavailableException.class, () -> client().getHostel(42L));
    }

    @Test
    void getHostel_503_isUnavailable() {
        respond(503, "text/plain", "down");
        assertThrows(HostelServiceUnavailableException.class, () -> client().getHostel(42L));
    }

    @Test
    void getHostel_other4xx_isInvalidResponse() {
        boolean contextRegistered = false;
        for (int status : new int[]{400, 401, 403}) {
            if (contextRegistered) {
                server.removeContext("/hostels/");
            }
            respond(status, "application/json", "{}");
            contextRegistered = true;
            assertThrows(HostelServiceInvalidResponseException.class, () -> client().getHostel(42L),
                    "HTTP " + status);
        }
    }

    @Test
    void getHostel_malformedJson_isInvalidResponse() {
        respond(200, "application/json", "{this is not json");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getHostel(42L));
    }

    @Test
    void getHostel_nonJsonBody_isInvalidResponse() {
        respond(200, "text/html", "<html>hello</html>");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getHostel(42L));
    }

    @Test
    void getHostel_emptyBody_isInvalidResponse() {
        respond(200, "application/json", "");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getHostel(42L));
    }

    @Test
    void getHostel_missingRequiredField_isInvalidResponse() {
        respond(200, "application/json", "{\"id\": 42, \"city\": \"Bhopal\", \"rentPerMonth\": 100.0}");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getHostel(42L));
    }

    @Test
    void getHostel_idMismatch_isInvalidResponse() {
        respond(200, "application/json",
                "{\"id\": 99, \"name\": \"Other\", \"city\": \"Bhopal\", \"rentPerMonth\": 100.0}");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getHostel(42L));
    }

    @Test
    void getHostel_readTimeout_isUnavailable() {
        server.createContext("/hostels/", exchange -> {
            try {
                Thread.sleep(2_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });

        long start = System.nanoTime();
        assertThrows(HostelServiceUnavailableException.class, () -> client().getHostel(42L));
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        // Gave up near the 400 ms read timeout, long before the server's 2 s delay.
        org.junit.jupiter.api.Assertions.assertTrue(elapsedMs < 1_500, "took " + elapsedMs + " ms");
    }

    @Test
    void getHostel_connectionRefused_isUnavailable() {
        int closedPort = server.getAddress().getPort();
        server.stop(0);

        HostelClient client = clientFor(closedPort, Duration.ofMillis(500), Duration.ofMillis(400));

        assertThrows(HostelServiceUnavailableException.class, () -> client.getHostel(42L));
    }

    // ── getOwnedHostelIds (GET /hostels/my) ───────────────────────────────────

    // A JSON array of full HostelResponse objects, as the Hostel Service returns it.
    private static final String MY_HOSTELS_JSON = """
            [
              {"id": 3, "name": "North Block", "city": "Bhopal", "rentPerMonth": 5000.0,
               "genderPreference": "MALE", "totalRooms": 8, "availableRooms": 2, "ownerId": 7},
              {"id": 4, "name": "South Block", "city": "Indore", "rentPerMonth": 7000.0,
               "genderPreference": "FEMALE", "totalRooms": 6, "availableRooms": 6, "ownerId": 7}
            ]
            """;

    @Test
    void getOwnedHostelIds_returnsIdsAndForwardsTheCallersToken() {
        respond(200, "application/json", MY_HOSTELS_JSON);

        Set<Long> ids = client().getOwnedHostelIds("Bearer the.callers.token");

        assertEquals(Set.of(3L, 4L), ids);
        assertEquals("GET", lastMethod.get());
        assertEquals("/hostels/my", lastPath.get());
        assertEquals("Bearer the.callers.token", lastAuthorization.get());
    }

    @Test
    void getOwnedHostelIds_emptyArray_isEmptySet() {
        respond(200, "application/json", "[]");

        assertEquals(Set.of(), client().getOwnedHostelIds("Bearer t"));
    }

    @Test
    void getOwnedHostelIds_tokenRejectedByHostelService_isInvalidResponse() {
        respond(401, "application/json", "{}");

        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getOwnedHostelIds("Bearer t"));
    }

    @Test
    void getOwnedHostelIds_404_isInvalidResponse() {
        respond(404, "application/json", "{}");

        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getOwnedHostelIds("Bearer t"));
    }

    @Test
    void getOwnedHostelIds_5xx_isUnavailable() {
        respond(500, "application/json", "{}");

        assertThrows(HostelServiceUnavailableException.class, () -> client().getOwnedHostelIds("Bearer t"));
    }

    @Test
    void getOwnedHostelIds_bodyThatIsNotAnArray_isInvalidResponse() {
        respond(200, "application/json", "{\"content\": []}");

        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getOwnedHostelIds("Bearer t"));
    }

    @Test
    void getOwnedHostelIds_entryWithoutId_isInvalidResponse() {
        respond(200, "application/json", "[{\"name\": \"No id\"}]");

        assertThrows(HostelServiceInvalidResponseException.class, () -> client().getOwnedHostelIds("Bearer t"));
    }

    @Test
    void getOwnedHostelIds_readTimeout_isUnavailable() {
        server.createContext("/hostels/", exchange -> {
            try {
                Thread.sleep(2_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });

        assertThrows(HostelServiceUnavailableException.class, () -> client().getOwnedHostelIds("Bearer t"));
    }

    @Test
    void getOwnedHostelIds_connectionRefused_isUnavailable() {
        int closedPort = server.getAddress().getPort();
        server.stop(0);

        HostelClient client = clientFor(closedPort, Duration.ofMillis(500), Duration.ofMillis(400));

        assertThrows(HostelServiceUnavailableException.class, () -> client.getOwnedHostelIds("Bearer t"));
    }
}
