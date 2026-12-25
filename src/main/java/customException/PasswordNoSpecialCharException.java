package com.bookingmanager.bookingmanager.customException;

public class PasswordNoSpecialCharException extends RuntimeException {
    public PasswordNoSpecialCharException(String message) {
        super(message);
    }
}