package com.shreyansh.bookingservice.exception;

public class DuplicateBookingException extends RuntimeException {

    public DuplicateBookingException() {
        super("You already have an active booking for this hostel.");
    }

    public DuplicateBookingException(String message) {
        super(message);
    }
}
