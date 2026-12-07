package com.shreyansh.bookingservice.exception;

public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException() {
        super("Invalid request.");
    }

    public InvalidRequestException(String message) {
        super(message);
    }
}
