# FINDit Booking Service

Spring Boot service (port **8082**) that owns **booking requests**. A student asks to book a
place in a hostel; the request is stored as `PENDING`. The Hostel Service remains the source of
truth for users, logins and hostels. This service never stores users and has no login or
registration of its own.

> **Status: Stage 2A.** Only creating a booking and the student's own read endpoints exist.
> Owner accept/reject, cancellation, room reservation and hostel-deletion coordination are later stages.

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
- **Roles (this stage).** `STUDENT` can create and read their own bookings. `OWNER` and `ADMIN`
  get `403` on those endpoints. Only `GET /health` is public.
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

Errors share one shape: `{"timestamp", "status", "error", "message"}`, plus `fieldErrors` for
validation failures.

| Status | When |
|---|---|
| 400 | Validation failure, malformed body, bad parameter |
| 401 | Missing, invalid or expired token |
| 403 | Authenticated but not a `STUDENT` |
| 404 | Booking not found (or not yours), or hostel not found |
| 409 | The student already has an active booking for that hostel |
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
