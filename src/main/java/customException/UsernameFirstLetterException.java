package com.bookingmanager.bookingmanager.customException;

public class UsernameFirstLetterException extends RuntimeException {
    public UsernameFirstLetterException(String message) {
        super(message);
    }
}