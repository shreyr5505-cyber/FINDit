package com.shreyansh.bookingservice.exception;

/** Hostel Service could not be reached in time, or answered with a 5xx status. */
public class HostelServiceUnavailableException extends RuntimeException {

    public HostelServiceUnavailableException(String internalDetail) {
        super(internalDetail);
    }

    public HostelServiceUnavailableException(String internalDetail, Throwable cause) {
        super(internalDetail, cause);
    }
}
