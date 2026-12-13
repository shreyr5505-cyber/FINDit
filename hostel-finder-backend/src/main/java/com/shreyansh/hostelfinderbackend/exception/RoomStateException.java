package com.shreyansh.hostelfinderbackend.exception;

/**
 * A room reservation or release could not be completed safely (an invariant did not hold, or
 * the database kept failing after bounded retries). The transaction is rolled back, so nothing
 * is half-applied; the caller may retry.
 */
public class RoomStateException extends RuntimeException {

    public RoomStateException(String message) {
        super(message);
    }

    public RoomStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
