package com.shreyansh.bookingservice.controller;

import com.shreyansh.bookingservice.exception.InvalidRequestException;

/** Shared page/size checks for the list endpoints. */
final class Pagination {

    static final int MAX_PAGE_SIZE = 50;

    private Pagination() {
    }

    static void validate(int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("page must be 0 or greater.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
    }
}
