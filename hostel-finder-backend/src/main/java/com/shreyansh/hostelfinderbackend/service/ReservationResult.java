package com.shreyansh.hostelfinderbackend.service;

/** Outcome of a room reserve or release request from the Booking Service. */
public enum ReservationResult {
    /** A room was taken for this booking attempt. */
    RESERVED,
    /** This booking attempt already holds a room; nothing changed. */
    ALREADY_RESERVED,
    /** No room is available; nothing changed. */
    NO_ROOMS,
    /** This attempt was already given up (released), so it can never take a room. */
    FENCED,
    /** The room held by this booking attempt was returned. */
    RELEASED,
    /** The attempt was already released; nothing changed. */
    ALREADY_RELEASED
}
