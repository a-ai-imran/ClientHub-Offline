package com.bookingmanager.bookingmanager.customException;

public class PasswordNoCapitalLetterException extends RuntimeException {
    public PasswordNoCapitalLetterException(String message) {
        super(message);
    }
}