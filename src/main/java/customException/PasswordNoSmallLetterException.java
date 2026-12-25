package com.bookingmanager.bookingmanager.customException;

public class PasswordNoSmallLetterException extends RuntimeException {
    public PasswordNoSmallLetterException(String message) {
        super(message);
    }
}