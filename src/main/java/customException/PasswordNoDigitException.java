package com.bookingmanager.bookingmanager.customException;

public class PasswordNoDigitException extends RuntimeException {
    public PasswordNoDigitException(String message) {
        super(message);
    }
}