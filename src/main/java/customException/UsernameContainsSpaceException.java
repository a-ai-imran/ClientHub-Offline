package com.bookingmanager.bookingmanager.customException;

public class UsernameContainsSpaceException extends RuntimeException {
    public UsernameContainsSpaceException(String message) {
        super(message);
    }
}