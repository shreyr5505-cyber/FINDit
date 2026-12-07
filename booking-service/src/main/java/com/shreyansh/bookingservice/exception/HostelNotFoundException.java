package com.shreyansh.bookingservice.exception;

/** The Hostel Service answered 404 for the requested hostel id. */
public class HostelNotFoundException extends RuntimeException {

    public HostelNotFoundException(Long hostelId) {
        super("Hostel not found.");
    }
}
