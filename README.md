# FINDit – Hostel Finder

FINDit helps students discover, evaluate and book hostels, and lets hostel owners list their places and decide on booking requests. It is built as a React frontend talking to two independent Spring Boot services, each with its own MySQL database.

## Architecture

```text
                    ┌──────────────────────────────┐
                    │  React frontend  (Vite)      │
                    │  http://localhost:5173       │
                    └───────┬──────────────┬───────┘
          Bearer JWT        │              │        Bearer JWT
                            ▼              ▼
        ┌──────────────────────────┐  ┌──────────────────────────┐
        │  Hostel Service  :8081   │  │  Booking Service  :8082  │
        │  users, login, hostels,  │◄─┤  booking requests and    │
        │  reviews, favorites,     │  │  owner decisions         │
        │  room inventory          │  │                          │
        └────────────┬─────────────┘  └────────────┬─────────────┘
                     │                             │
              MySQL: hostelfinder          MySQL: findit_booking
```

| Part | Port | Owns |
|---|---|---|
| `hostel-finder-frontend` | 5173 | The user interface |
| `hostel-finder-backend` (Hostel Service) | 8081 | Users and authentication, hostels, reviews, favorites, and each hostel's room count. Database `hostelfinder` |
| `booking-service` (Booking Service) | 8082 | Booking requests and the owner's decision on each. Database `findit_booking` |

How they work together:

- **One login.** Users log in at the Hostel Service, which issues a JWT. The frontend sends that same token to both services, and the Booking Service verifies it with the same `JWT_SECRET`. The Booking Service has no users or login of its own.
- **Separate databases.** There are no cross-database foreign keys. A booking stores a snapshot of the hostel's name, city and rent taken when it was requested.
- **Room reservation.** When an owner accepts a request, the Booking Service asks the Hostel Service to reserve one room and only then marks the booking `CONFIRMED`. Cancelling a confirmed booking gives the room back once. These calls use short-lived service tokens signed with a separate secret (`SERVICE_TOKEN_SECRET`); user tokens are never accepted on those internal endpoints. Details are in [`booking-service/README.md`](booking-service/README.md).

### Roles

| Role | Can do |
|---|---|
| Visitor | Browse and search hostels, read hostel details and reviews |
| `STUDENT` | Everything a visitor can, plus: write, edit and delete own reviews, save favorites, request a booking, view and cancel own bookings |
| `OWNER` | Add, edit and delete own hostels; see booking requests for own hostels; accept or reject them |
| `ADMIN` | Has an admin page. The backend currently has one admin endpoint (`GET /admin/test`), so that page only confirms admin access |

Public registration creates `STUDENT` or `OWNER` accounts only. An administrator is created by configuration (see below).

## Tech Stack

**Backend (both services)**
- Java 21, Spring Boot 4
- Spring Security with JWT (jjwt)
- Spring Data JPA / Hibernate, MySQL
- BCrypt password hashing (Hostel Service)
- Maven
- Swagger / OpenAPI (Hostel Service)

**Frontend**
- React, React Router
- Vite
- Axios
- Plain CSS (design tokens in `src/styles/tokens.css`)

## Features

- Registration and login with JWT, role-based access
- Hostel search, filters, sorting and pagination
- Hostel details, reviews and ratings, favorites
- Booking requests, My Bookings, cancellation
- Owner dashboard: hostel management and booking decisions
- Room availability kept correct under concurrent requests
- Input validation and consistent error responses in both services

## Project Structure

```text
FINDit/
├── hostel-finder-backend/    Hostel Service (Spring Boot, port 8081)
├── booking-service/          Booking Service (Spring Boot, port 8082)
├── hostel-finder-frontend/   React + Vite app (port 5173)
├── .gitignore
└── README.md
```

## Prerequisites

- Java 21
- Node.js and npm
- MySQL 8
- Git

(Maven is not needed separately: each service includes the Maven wrapper.)

## Setup

### 1. Create the databases

```sql
CREATE DATABASE hostelfinder    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE findit_booking  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Tables are created automatically when each service starts.

### 2. Choose your secrets

You need three values. Use long random strings (at least 32 characters), for example `openssl rand -base64 48`:

| Secret | Used by | Rule |
|---|---|---|
| `JWT_SECRET` | Hostel Service and Booking Service | The **same** value in both |
| `SERVICE_TOKEN_SECRET` | Hostel Service and Booking Service | The **same** value in both, and **different** from `JWT_SECRET` |
| Database password | Each service for its own database | Whatever your MySQL user has |

Never commit real values. The services read them from environment variables, and each service has a `.env.example` that lists the names with placeholders.

### 3. Environment variables

**Hostel Service** (`hostel-finder-backend`)

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `DB_PASSWORD` | yes | | MySQL password |
| `JWT_SECRET` | yes | | Signs and verifies user tokens |
| `SERVICE_TOKEN_SECRET` | for room reservation | unset | Verifies service tokens on `/internal/**`. If unset, those endpoints refuse every request and the rest of the service still works |
| `DB_URL` | no | `jdbc:mysql://localhost:3306/hostelfinder` | JDBC URL |
| `DB_USERNAME` | no | `root` | MySQL user |
| `JWT_EXPIRATION` | no | `86400000` | Token lifetime in ms (24 h) |
| `CORS_ALLOWED_ORIGINS` | no | `http://localhost:5173` | Browser origins allowed (comma-separated) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_FULL_NAME` | no | unset | Creates the first admin account at startup if both email and password are set (password at least 8 characters) |

**Booking Service** (`booking-service`)

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `BOOKING_DB_PASSWORD` | yes | | MySQL password |
| `JWT_SECRET` | yes | | Same value as the Hostel Service |
| `SERVICE_TOKEN_SECRET` | yes | | Same value as the Hostel Service |
| `BOOKING_DB_URL` | no | `jdbc:mysql://localhost:3306/findit_booking` | JDBC URL |
| `BOOKING_DB_USERNAME` | no | `root` | MySQL user |
| `HOSTEL_SERVICE_URL` | no | `http://localhost:8081` | Where the Hostel Service is |
| `CORS_ALLOWED_ORIGINS` | no | `http://localhost:5173` | Browser origins allowed (comma-separated) |

More optional settings (timeouts, recovery) are listed in [`booking-service/README.md`](booking-service/README.md).

**Frontend** (`hostel-finder-frontend/.env.local`, see `.env.example`)

| Variable | Default | Purpose |
|---|---|---|
| `VITE_HOSTEL_API_BASE_URL` | `http://localhost:8081` | Hostel Service URL |
| `VITE_BOOKING_API_BASE_URL` | `http://localhost:8082` | Booking Service URL |
| `VITE_API_BASE_URL` | | Older single-backend setting; still used as a fallback for the Hostel Service URL |

### 4. Start everything

Start the services in this order, each in its own terminal. Booking Service calls the Hostel Service, so start that one first.

**Hostel Service**

```powershell
cd hostel-finder-backend
$env:DB_PASSWORD = "your-mysql-password"
$env:JWT_SECRET = "your-jwt-secret"
$env:SERVICE_TOKEN_SECRET = "your-service-token-secret"
# optional: create an admin account on first start
$env:ADMIN_EMAIL = "admin@example.com"
$env:ADMIN_PASSWORD = "choose-a-strong-password"
.\mvnw.cmd spring-boot:run
```

**Booking Service**

```powershell
cd booking-service
$env:BOOKING_DB_PASSWORD = "your-mysql-password"
$env:JWT_SECRET = "your-jwt-secret"                       # same as the Hostel Service
$env:SERVICE_TOKEN_SECRET = "your-service-token-secret"   # same as the Hostel Service
.\mvnw.cmd spring-boot:run
```

**Frontend**

```bash
cd hostel-finder-frontend
npm install
npm run dev
```

On macOS or Linux use `export NAME=value` instead of `$env:NAME = "value"`, and `./mvnw` instead of `.\mvnw.cmd`.

Then open `http://localhost:5173`. Quick checks: `http://localhost:8081/swagger-ui.html` (Hostel Service API docs) and `http://localhost:8082/health` (Booking Service).

### 5. Try it

1. Register an **owner**, log in, add a hostel from the Owner dashboard.
2. Register a **student**, open the hostel, send a booking request.
3. Log in as the owner, accept or reject the request on the dashboard.
4. As the student, see the result in **My Bookings**; cancel if you like.

## API Documentation

- Hostel Service: Swagger UI at `http://localhost:8081/swagger-ui.html`
- Booking Service: endpoint table and error codes in [`booking-service/README.md`](booking-service/README.md)

## Tests and Checks

Backend tests use an in-memory H2 database, so they need neither MySQL nor any environment variables:

```powershell
cd hostel-finder-backend
.\mvnw.cmd clean test

cd ..\booking-service
.\mvnw.cmd clean test
```

Frontend:

```bash
cd hostel-finder-frontend
npm run lint
npm run build
```

## Security

- Passwords are hashed with BCrypt and never stored in the browser.
- Both services authenticate with the same signed JWT; the Booking Service never sees a password.
- Calls between the services use a separate, short-lived service token; user tokens do not work on internal endpoints.
- CORS lists exact origins (no wildcard) and does not change authorization: every request still needs a valid token and the right role.
- The frontend keeps the token in `localStorage` so a refresh does not log the user out. Like any script-readable storage, it is exposed if the site suffers a script-injection (XSS) flaw, so keep dependencies current and avoid rendering untrusted HTML.
- Secrets are supplied through environment variables and must never be committed.

## Known Limitations

- The admin page only confirms admin access. There are no admin APIs yet for managing users or overseeing bookings.
- Deleting a hostel is not yet blocked when students hold confirmed bookings there; the backend will refuse only once that check is added. The owner dashboard shows whatever the server answers.
- While the Hostel Service is unreachable during an acceptance, that booking cannot be cancelled or rejected until recovery clears it (it runs every 30 seconds by default and keeps retrying).
- The Hostel Service returns 403 (not 401) when a token is missing or invalid; the frontend ends the session itself when the token's expiry has passed.

## Project Status

Developed as a full-stack project to explore backend development, REST APIs, authentication, microservice communication, database management and frontend-backend integration.

## Author

Shreyansh R Nagar
