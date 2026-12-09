package com.shreyansh.bookingservice.exception;

/** The Hostel Service had no room to reserve; the booking stays PENDING. */
public class NoRoomsAvailableException extends RuntimeException {

    public NoRoomsAvailableException() {
        super("No rooms are available in this hostel.");
    }
}
