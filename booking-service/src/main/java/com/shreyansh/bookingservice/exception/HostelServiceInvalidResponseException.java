package com.shreyansh.bookingservice.exception;

/** Hostel Service answered, but not with something this service can safely use. */
public class HostelServiceInvalidResponseException extends RuntimeException {

    public HostelServiceInvalidResponseException(String internalDetail) {
        super(internalDetail);
    }

    public HostelServiceInvalidResponseException(String internalDetail, Throwable cause) {
        super(internalDetail, cause);
    }
}
