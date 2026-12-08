# FINDit Booking Service

Spring Boot service (port **8082**) that owns **booking requests**. A student asks to book a
place in a hostel; the request is stored as `PENDING`. The Hostel Service remains the source of
truth for users, logins and hostels. This service never stores users and has no login or
registration of its own.

> **Status: Stage 2B.** Students can create, read and cancel (PENDING only) their bookings, and
> owners can list and reject requests for their own hostels. **Accepting a booking is not
> implemented yet**: nothing in this service can mark a booking `CONFIRMED`, because that must only
> happen after a room is reserved in the Hostel Service (a later stage). Cancelling a `CONFIRMED`
> booking, which needs room release, is also a later stage.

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
- **Status changes are race-safe.** Cancel and reject lock the booking row for the duration of one
  short transaction and re-check the status, so two simultaneous changes cannot both succeed: the
  second gets `409`. No transaction is open during calls to the Hostel Service.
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
| `HOSTEL_SERVICE_URL` | no | `http://localhost:8081` | Base URL of the Hostel Service |
| `HOSTEL_SERVICE_CONNECT_TIMEOUT` | no | `2s` | Connection timeout for calls to the Hostel Service |
| `HOSTEL_SERVICE_READ_TIMEOUT` | no | `5s` | Read timeout for calls to the Hostel Service |

The service refuses to start if `JWT_SECRET` is missing or shorter than 32 bytes.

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
| `PATCH /bookings/{id}/cancel` | STUDENT | Cancel the caller's own `PENDING` booking. Other statuses give `409` (cancelling a `CONFIRMED` booking is a later stage). Someone else's booking gives `404`. |
| `GET /owner/bookings?status=&page=0&size=10` | OWNER | Bookings for the caller's own hostels, newest first. Optional `status` is `PENDING`, `CONFIRMED`, `REJECTED` or `CANCELLED`. `size` is 1 to 50. Includes the requesting student's e-mail. |
| `PATCH /owner/bookings/{id}/reject` | OWNER | Reject a `PENDING` booking on one of the caller's hostels. Optional body `{"reason": "max 255 chars"}`. Records who decided and when. Any other status gives `409`; another owner's booking gives `404`. |

Errors share one shape: `{"timestamp", "status", "error", "message"}`, plus `fieldErrors` for
validation failures.

| Status | When |
|---|---|
| 400 | Validation failure, malformed body, bad parameter |
| 401 | Missing, invalid or expired token |
| 403 | Authenticated but the wrong role for the endpoint |
| 404 | Booking not found (or not yours / not on your hostel), or hostel not found |
| 409 | The student already has an active booking for that hostel, or the booking's status does not allow the change (for example rejecting or cancelling a booking that is not `PENDING`) |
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
