package com.shreyansh.bookingservice.exception;

/** The booking is not in a state that allows the requested transition. */
public class InvalidBookingStateException extends RuntimeException {

    public InvalidBookingStateException(String message) {
        super(message);
    }
}
