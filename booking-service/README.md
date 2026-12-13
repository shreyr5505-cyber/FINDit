# FINDit Booking Service

Spring Boot service (port **8082**) that owns **booking requests**. A student asks to book a
place in a hostel; the request is stored as `PENDING`. The Hostel Service remains the source of
truth for users, logins and hostels. This service never stores users and has no login or
registration of its own.

> **Status: Stage 2C.** Students create, read and cancel bookings; owners list, accept and reject
> requests for their own hostels. Accepting reserves one room in the Hostel Service first, and a
> booking only becomes `CONFIRMED` if that reservation succeeded. Cancelling a `CONFIRMED` booking
> gives the room back exactly once. Admin booking oversight and hostel-deletion coordination are
> later stages.

## Architecture

```
React frontend ──JWT──► Booking Service :8082 ──REST (no token)──► Hostel Service :8081
                              │                                          │
                        MySQL findit_booking                       MySQL hostelfinder
```

- **Separate database.** `findit_booking` is owned by this service. There are no cross-database
  foreign keys: `hostel_id` is a logical reference, and `hostel_name`, `hostel_city` and
  `rent_per_month` are a snapshot copied from the Hostel Service when the request is made.
- **Authentication.** Users log in at the Hostel Service. Booking Service verifies the same JWT
  with the same signing secret. The token carries `sub` (the user's e-mail) and a `role` claim
  (`STUDENT`, `OWNER` or `ADMIN`). The student identity of a booking is always the verified token
  subject; nothing identity-related is read from a request body.
- **Roles.** `STUDENT` manages their own bookings. `OWNER` manages requests for hostels they own
  (under `/owner/**`). `ADMIN` has no booking endpoints yet and gets `403`. Only `GET /health`
  is public.
- **Owner authorization.** The owner's hostels are never taken from the request. For every owner
  call the service forwards the caller's own `Authorization` header to the Hostel Service's
  `GET /hostels/my`, which answers with the hostels that token's user owns. A booking for any other
  hostel is reported as `404`, exactly like a booking that does not exist.
- **Status changes are race-safe.** Every status change locks the booking row for one short
  transaction and re-checks the status, so two simultaneous changes cannot both succeed: the
  second gets `409`. No transaction is open during calls to the Hostel Service (the single
  exception is recovery, below).
- **Accepting and room reservation.** The Hostel Service owns `availableRooms`; this service owns
  booking status. To accept, the service (1) marks the acceptance as in progress and numbers the
  attempt, (2) asks the Hostel Service to reserve one room for `(booking id, attempt)`, and only
  then (3) marks the booking `CONFIRMED`. Reserve and release are idempotent on the Hostel Service
  side, keyed by that pair, so repeating a call never changes the room count twice.
- **No races with an acceptance in progress.** While an acceptance waits for the Hostel Service,
  the booking is marked and cancel, reject and a second accept all return `409`.
- **Browser access (CORS).** The React frontend calls this service directly. Only the origins in
  `CORS_ALLOWED_ORIGINS` may do so, with `GET`, `POST`, `PATCH` and `OPTIONS`, and the `Authorization`
  and `Content-Type` headers. Credentials (cookies) are not enabled. Pre-flight requests are answered
  before authentication; real requests still need a valid token and the right role.
- **Service-to-service security.** Calls to the Hostel Service's `/internal/**` endpoints carry a
  60-second token signed with `SERVICE_TOKEN_SECRET` (issuer `booking-service`, audience
  `hostel-service`, scope `rooms`, no user role). That secret is separate from `JWT_SECRET`: a
  user token is never accepted there and a service token is never accepted as a user token.
- **One active booking per student per hostel.** `PENDING` and `CONFIRMED` bookings are active
  (`active_flag = 1`); `REJECTED` and `CANCELLED` bookings are inactive (`active_flag = NULL`).
  A unique key on `(student_email, hostel_id, active_flag)` enforces this in the database, so
  simultaneous duplicate requests cannot both succeed. This is a deliberate simplification:
  there is no date-overlap logic, and a student may request the same hostel again once the
  earlier request is `REJECTED` or `CANCELLED`.

## Prerequisites

- Java 21
- Maven (or the included `./mvnw`)
- MySQL 8 for running the service (tests do **not** need MySQL)
- The Hostel Service running on `HOSTEL_SERVICE_URL` for real booking creation

## Environment variables

Copy `.env.example` for reference; the values are read from the environment, never from files in
the repository.

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `BOOKING_DB_URL` | no | `jdbc:mysql://localhost:3306/findit_booking` | JDBC URL |
| `BOOKING_DB_USERNAME` | no | `root` | Database user |
| `BOOKING_DB_PASSWORD` | **yes** | none | Database password |
| `JWT_SECRET` | **yes** | none | Must be identical to the Hostel Service's `JWT_SECRET`; at least 32 bytes |
| `SERVICE_TOKEN_SECRET` | **yes** | none | Must be identical to the Hostel Service's `SERVICE_TOKEN_SECRET`, different from `JWT_SECRET`; at least 32 bytes |
| `BOOKING_RECOVERY_ENABLED` | no | `true` | Turns the recovery timer on or off |
| `BOOKING_RECOVERY_INTERVAL` | no | `PT30S` | How often recovery runs (ISO-8601 duration) |
| `BOOKING_RECOVERY_STALE_AFTER` | no | `PT60S` | How old an unfinished acceptance must be before recovery gives it up |
| `HOSTEL_SERVICE_URL` | no | `http://localhost:8081` | Base URL of the Hostel Service |
| `CORS_ALLOWED_ORIGINS` | no | `http://localhost:5173` | Browser origins allowed to call this service (comma-separated, no wildcard) |
| `HOSTEL_SERVICE_CONNECT_TIMEOUT` | no | `2s` | Connection timeout for calls to the Hostel Service |
| `HOSTEL_SERVICE_READ_TIMEOUT` | no | `5s` | Read timeout for calls to the Hostel Service |

The service refuses to start if `JWT_SECRET` or `SERVICE_TOKEN_SECRET` is missing or shorter than 32 bytes.

## Database setup

```sql
CREATE DATABASE findit_booking CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Tables and indexes are created on startup (`spring.jpa.hibernate.ddl-auto=update`). The `bookings`
table has the unique key `uq_active_booking` and indexes on `student_email` and
`(hostel_id, status)`.

## Run

```bash
export BOOKING_DB_PASSWORD='...'
export JWT_SECRET='...same value as the Hostel Service...'
./mvnw spring-boot:run
```

Check it is up: `curl http://localhost:8082/health`

## Tests

```bash
./mvnw test
```

Tests use the `test` profile (in-memory H2 in MySQL mode, a dummy JWT secret, no real
credentials). Full-context test classes activate it explicitly with `@ActiveProfiles("test")`.
No test contacts a real Hostel Service: the client is tested against a local HTTP server that
imitates it, and the controller tests replace the client.

## Endpoints

All responses are JSON. Authenticate with `Authorization: Bearer <JWT from the Hostel Service>`.

| Method and path | Role | Description |
|---|---|---|
| `GET /health` | public | Liveness check |
| `POST /bookings` | STUDENT | Create a `PENDING` booking. Body: `{"hostelId": 1, "notes": "optional, max 500 chars"}`. `201` with the booking. |
| `GET /bookings/my?page=0&size=10` | STUDENT | The caller's bookings, newest first. `size` is 1 to 50. |
| `GET /bookings/{id}` | STUDENT | One of the caller's bookings. Someone else's booking, or a missing one, both give `404`. |
| `PATCH /bookings/{id}/cancel` | STUDENT | Cancel the caller's own `PENDING` or `CONFIRMED` booking. Cancelling a `CONFIRMED` booking also gives its room back to the Hostel Service, once; if the Hostel Service cannot be reached the booking is still cancelled and the release is retried by recovery. Other statuses, or an acceptance in progress, give `409`. Someone else's booking gives `404`. |
| `GET /owner/bookings?status=&page=0&size=10` | OWNER | Bookings for the caller's own hostels, newest first. Optional `status` is `PENDING`, `CONFIRMED`, `REJECTED` or `CANCELLED`. `size` is 1 to 50. Includes the requesting student's e-mail. |
| `PATCH /owner/bookings/{id}/accept` | OWNER | Accept a `PENDING` booking on one of the caller's hostels: reserve one room, then confirm. `200` with the `CONFIRMED` booking (repeating it on a `CONFIRMED` booking returns it unchanged and reserves nothing more). `409` if no room is available (the booking stays `PENDING`), if it is not `PENDING`, or if an acceptance is already in progress. `503` or `502` if the Hostel Service cannot be reached or understood, in which case the booking is not confirmed. Another owner's booking gives `404`. |
| `PATCH /owner/bookings/{id}/reject` | OWNER | Reject a `PENDING` booking on one of the caller's hostels. Optional body `{"reason": "max 255 chars"}`. Records who decided and when. Any other status, or an acceptance in progress, gives `409`; another owner's booking gives `404`. Rejecting never touches room availability. |

Errors share one shape: `{"timestamp", "status", "error", "message"}`, plus `fieldErrors` for
validation failures.

| Status | When |
|---|---|
| 400 | Validation failure, malformed body, bad parameter |
| 401 | Missing, invalid or expired token |
| 403 | Authenticated but the wrong role for the endpoint |
| 404 | Booking not found (or not yours / not on your hostel), or hostel not found |
| 409 | The student already has an active booking for that hostel, the booking's status does not allow the change, an acceptance is in progress, or no room is available |
| 502 | The Hostel Service answered with something unusable |
| 503 | The Hostel Service is unreachable, timed out or returned 5xx |
| 500 | Unexpected error (no internal details are returned) |

## How it talks to the Hostel Service

On `POST /bookings` the service calls the Hostel Service's public endpoint
`GET {HOSTEL_SERVICE_URL}/hostels/{hostelId}` with Spring's `RestClient` (JDK HTTP client,
HTTP/1.1, connect and read timeouts from the variables above). It sends no token because that
endpoint is public.

| Hostel Service answer | Result |
|---|---|
| `200` with `id`, `name`, `city`, `rentPerMonth` | Snapshot stored, booking created |
| `404` | `404 Hostel not found`, nothing stored |
| Timeout, connection failure, `5xx` | `503`, nothing stored |
| Other `4xx`, unreadable body, missing fields, different `id` | `502`, nothing stored |

A booking is never created from data that did not come from a successful Hostel Service response.
No HTTP call is made while a database transaction is open.

For the owner endpoints it also calls the authenticated `GET {HOSTEL_SERVICE_URL}/hostels/my`,
forwarding the owner's `Authorization` header unchanged, and uses only the hostel ids in the
answer. The token is never logged.

| Hostel Service answer to `GET /hostels/my` | Result |
|---|---|
| `200` with a JSON array of hostels | Those hostel ids define what the owner may see and change |
| Timeout, connection failure, `5xx` | `503`, nothing is read or changed |
| Any `4xx` (for example it does not accept the token), unreadable body, entry without an id | `502`, nothing is read or changed |

### Room reservation calls

On accept and on cancelling a `CONFIRMED` booking the service calls the Hostel Service's internal
endpoints with a service token (never the user's token):

| Call | Meaning of the answers |
|---|---|
| `POST /internal/hostels/{id}/rooms/reserve` `{"bookingId", "attempt"}` | `200` a room is held for that attempt (newly taken or already held); `409` with `NO_ROOMS` or `FENCED`; `404` hostel gone |
| `POST /internal/hostels/{id}/rooms/release` `{"bookingId", "attempt"}` | `200` the room is back, was already back, or the attempt is now fenced so it can never take one; `404` hostel gone (nothing to release) |

Timeouts, connection failures and `5xx` leave the outcome unknown: the booking is never confirmed
on such an answer.

## Recovery

A timer (every 30 seconds by default) finishes work that a failure left half done. Each step is
idempotent, and a failure on one booking never stops the others.

- **Unfinished acceptance** (the Hostel Service's answer never arrived and the attempt is older than
  `BOOKING_RECOVERY_STALE_AFTER`): the attempt is released, which also fences it so a late
  reservation for it can never succeed, and only then is the marker cleared. The owner can accept
  again (with the next attempt number), and cancel or reject work again. While the Hostel Service
  stays unreachable the marker stays, which keeps the booking safe but unchangeable.
- **Cancelled booking whose room release was not confirmed:** the release is retried until the
  Hostel Service confirms it.

Recovery holds one row lock across a single idempotent release call; this is the only database
transaction in the service that spans a remote call.
