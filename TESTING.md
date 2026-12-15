# FINDit – Test Cases and Results

## 1. Testing Overview

FINDit was tested through automated backend unit/integration tests and manual frontend workflow testing.

The testing focused on authentication, hostel management, booking operations, room reservation, cancellation, authorization, and communication between the two Spring Boot services.

## 2. Automated Backend Testing

Automated tests were executed using Maven and JUnit.

| Service | Test Cases Passed | Failures | Errors |
|---|---:|---:|---:|
| Hostel Service | 148 | 0 | 0 |
| Booking Service | 213 | 0 | 0 |
| **Total** | **361** | **0** | **0** |

The tests cover service logic, REST controllers, security, booking workflows, room reservation operations, error handling, and concurrency-related scenarios.

## 3. Manual Frontend Testing

The following workflows were manually tested through the React frontend.

| ID | Test Scenario | Expected Result | Actual Result |
|---|---|---|---|
| TC-01 | Student views hostel listings | Available hostels are displayed | Passed |
| TC-02 | Student creates a booking request | Booking status becomes PENDING | Passed |
| TC-03 | Student requests another active booking for the same hostel | Duplicate active booking is prevented | Passed |
| TC-04 | Student cancels a pending booking | Booking status becomes CANCELLED | Passed |
| TC-05 | Student books the hostel again after cancellation | New booking request is accepted | Passed |
| TC-06 | Owner views booking requests | Requests for owner's hostels are displayed | Passed |
| TC-07 | Owner accepts a pending booking | Booking status becomes CONFIRMED | Passed |
| TC-08 | Room availability after confirmation | Available room count decreases by one | Passed |
| TC-09 | Student cancels a confirmed booking | Booking is cancelled and room availability is restored | Passed |
| TC-10 | Owner rejects a pending booking | Booking status becomes REJECTED | Passed |

## 4. API and Documentation Testing

Both backend services expose Swagger UI for API documentation and testing.

- Hostel Service: http://localhost:8081/swagger-ui.html
- Booking Service: http://localhost:8082/swagger-ui.html

The API documentation exposes the available endpoints, request structures, response formats, and HTTP operations.

## 5. Important Functional Validations

- Duplicate active bookings for the same student and hostel are prevented.
- Only authorized owners can manage booking requests for their hostels.
- Students can cancel eligible bookings.
- Room availability is updated when bookings are confirmed or cancelled.
- Hostel deletion is blocked when active room reservations exist.
- Booking and Hostel Services communicate through REST APIs.

## 6. Testing Limitations

- The insufficient-room scenario was covered by automated backend reservation and concurrency tests but was not separately verified through a manual frontend test.
- The complete admin hostel-management dashboard is not implemented.
- Testing was performed in a local development environment using MySQL and an in-memory H2 test database.

## 7. Conclusion

The automated backend tests and manual frontend workflows verified the main functional requirements of FINDit.

Both backend services completed their recorded automated test suites without failures or errors. The manually tested student and owner workflows also behaved as expected.