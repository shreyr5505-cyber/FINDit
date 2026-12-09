package com.shreyansh.bookingservice.client;

import com.shreyansh.bookingservice.config.HostelClientConfig;
import com.shreyansh.bookingservice.exception.HostelNotFoundException;
import com.shreyansh.bookingservice.exception.HostelServiceInvalidResponseException;
import com.shreyansh.bookingservice.exception.HostelServiceUnavailableException;
import com.shreyansh.bookingservice.security.ServiceTokenProvider;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.sun.net.httpserver.HttpExchange;

/**
 * The internal room endpoints as seen from the Booking Service, against a local HTTP server that
 * imitates the Hostel Service. Real client, real timeouts, nothing mocked at the HTTP boundary.
 */
class RoomReservationClientTest {

    private static final String SERVICE_SECRET = "client-test-service-secret-comfortably-longer-than-32-bytes";

    private HttpServer server;
    private ExecutorService executor;
    private final AtomicReference<String> lastMethod = new AtomicReference<>();
    private final AtomicReference<String> lastPath = new AtomicReference<>();
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<String> lastAuthorization = new AtomicReference<>();
    private final AtomicReference<String> lastContentType = new AtomicReference<>();
    private volatile int responseStatus = 200;
    private volatile String responseBody = "{}";
    private volatile long responseDelayMillis = 0;
    @BeforeEach
    void startServer() throws IOException {
        executor = Executors.newCachedThreadPool();
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(executor);
        server.createContext("/internal/", this::handleRequest);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        executor.shutdownNow();
    }

    private RoomReservationClient clientFor(int port) {
        return new RoomReservationClient(
                HostelClientConfig.buildRestClient("http://127.0.0.1:" + port, Duration.ofMillis(500), Duration.ofMillis(400)),
                new ServiceTokenProvider(SERVICE_SECRET));
    }

    private RoomReservationClient client() {
        return clientFor(server.getAddress().getPort());
    }

    private void respond(int status, String body) {
        responseStatus = status;
        responseBody = body;
        responseDelayMillis = 0;
    }

    private void respondSlowly() {
        responseDelayMillis = 2_000;
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        lastMethod.set(exchange.getRequestMethod());
        lastPath.set(exchange.getRequestURI().getPath());
        lastBody.set(new String(
                exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        lastAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
        lastContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));

        if (responseDelayMillis > 0) {
            try {
                Thread.sleep(responseDelayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
            return;
        }

        byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(responseStatus, bytes.length == 0 ? -1 : bytes.length);

        if (bytes.length > 0) {
            exchange.getResponseBody().write(bytes);
        }
        exchange.close();
    }


    // ── what is sent ──────────────────────────────────────────────────────────

    @Test
    void reserve_sendsTheBookingAndAttemptWithAShortLivedServiceToken() {
        respond(200, "{\"result\":\"RESERVED\"}");

        client().reserve(7L, 42L, 3);

        assertEquals("POST", lastMethod.get());
        assertEquals("/internal/hostels/7/rooms/reserve", lastPath.get());
        assertTrue(lastContentType.get().startsWith("application/json"));
        assertTrue(lastBody.get().contains("\"bookingId\":42"), lastBody.get());
        assertTrue(lastBody.get().contains("\"attempt\":3"), lastBody.get());

        assertTrue(lastAuthorization.get().startsWith("Bearer "));
        String token = lastAuthorization.get().substring("Bearer ".length());
        Claims claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SERVICE_SECRET.getBytes(StandardCharsets.UTF_8)))
                .build().parseSignedClaims(token).getPayload();
        assertEquals("booking-service", claims.getIssuer());
        assertTrue(claims.getAudience().contains("hostel-service"));
        assertEquals("rooms", claims.get("scope", String.class));
        assertNull(claims.get("role"), "a service token must carry no user role");
        assertEquals(60_000L, claims.getExpiration().getTime() - claims.getIssuedAt().getTime());
    }

    @Test
    void release_usesTheReleaseEndpointWithAServiceToken() {
        respond(200, "{\"result\":\"RELEASED\"}");

        client().release(7L, 42L, 3);

        assertEquals("POST", lastMethod.get());
        assertEquals("/internal/hostels/7/rooms/release", lastPath.get());
        assertTrue(lastBody.get().contains("\"bookingId\":42"));
        assertTrue(lastBody.get().contains("\"attempt\":3"));
        assertTrue(lastAuthorization.get().startsWith("Bearer "));
    }

    // ── reserve results ───────────────────────────────────────────────────────

    @Test
    void reserve_reservedAndAlreadyReserved_bothMeanARoomIsHeld() {
        respond(200, "{\"result\":\"RESERVED\"}");
        assertEquals(RoomReservationClient.ReserveResult.RESERVED, client().reserve(7L, 42L, 1));


        respond(200, "{\"result\":\"ALREADY_RESERVED\"}");
        assertEquals(RoomReservationClient.ReserveResult.RESERVED, client().reserve(7L, 42L, 1));
    }

    @Test
    void reserve_409NoRooms_isNoRooms() {
        respond(409, "{\"result\":\"NO_ROOMS\"}");
        assertEquals(RoomReservationClient.ReserveResult.NO_ROOMS, client().reserve(7L, 42L, 1));
    }

    @Test
    void reserve_409Fenced_isFenced() {
        respond(409, "{\"result\":\"FENCED\"}");
        assertEquals(RoomReservationClient.ReserveResult.FENCED, client().reserve(7L, 42L, 1));
    }

    @Test
    void reserve_409WithAnUnknownOrEmptyBody_isInvalidResponse() {
        respond(409, "{\"result\":\"SOMETHING_ELSE\"}");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().reserve(7L, 42L, 1));

        respond(409, "");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().reserve(7L, 42L, 1));
    }

    @Test
    void reserve_404_isHostelNotFound() {
        respond(404, "{\"status\":404}");
        assertThrows(HostelNotFoundException.class, () -> client().reserve(7L, 42L, 1));
    }

    @Test
    void reserve_serviceTokenRefused_isInvalidResponse() {
        for (int status : new int[]{400, 401, 403}) {
            respond(status, "{}");
            assertThrows(HostelServiceInvalidResponseException.class, () -> client().reserve(7L, 42L, 1),
                    "HTTP " + status);
        }
    }

    @Test
    void reserve_5xx_isUnavailable() {
        respond(500, "{}");
        assertThrows(HostelServiceUnavailableException.class, () -> client().reserve(7L, 42L, 1));

        respond(503, "{\"status\":503}");
        assertThrows(HostelServiceUnavailableException.class, () -> client().reserve(7L, 42L, 1));
    }

    @Test
    void reserve_unknownResultEmptyOrMalformedBody_isInvalidResponse() {
        respond(200, "{\"result\":\"MAYBE\"}");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().reserve(7L, 42L, 1));

        respond(200, "");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().reserve(7L, 42L, 1));

        respond(200, "{not json");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().reserve(7L, 42L, 1));
    }

    @Test
    void reserve_readTimeout_isUnavailable() {
        respondSlowly();

        long start = System.nanoTime();
        assertThrows(HostelServiceUnavailableException.class, () -> client().reserve(7L, 42L, 1));

        assertTrue((System.nanoTime() - start) / 1_000_000 < 1_500, "should give up near the 400 ms read timeout");
    }

    @Test
    void reserve_connectionRefused_isUnavailable() {
        int closedPort = server.getAddress().getPort();
        server.stop(0);

        assertThrows(HostelServiceUnavailableException.class, () -> clientFor(closedPort).reserve(7L, 42L, 1));
    }

    // ── release results ───────────────────────────────────────────────────────

    @Test
    void release_everySuccessfulAnswerReturnsNormally() {
        for (String result : new String[]{"RELEASED", "ALREADY_RELEASED", "FENCED"}) {
            respond(200, "{\"result\":\"" + result + "\"}");
            client().release(7L, 42L, 1);
        }
    }

    @Test
    void release_hostelGone_hasNothingLeftToRelease() {
        respond(404, "{\"status\":404}");

        client().release(7L, 42L, 1);
    }

    @Test
    void release_5xx_isUnavailable() {
        respond(500, "{}");
        assertThrows(HostelServiceUnavailableException.class, () -> client().release(7L, 42L, 1));
    }

    @Test
    void release_serviceTokenRefused_isInvalidResponse() {
        respond(403, "{}");
        assertThrows(HostelServiceInvalidResponseException.class, () -> client().release(7L, 42L, 1));
    }

    @Test
    void release_readTimeout_isUnavailable() {
        respondSlowly();
        assertThrows(HostelServiceUnavailableException.class, () -> client().release(7L, 42L, 1));
    }

    @Test
    void release_connectionRefused_isUnavailable() {
        int closedPort = server.getAddress().getPort();
        server.stop(0);

        assertThrows(HostelServiceUnavailableException.class, () -> clientFor(closedPort).release(7L, 42L, 1));
    }
}
