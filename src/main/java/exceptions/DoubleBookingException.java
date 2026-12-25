package com.bookingmanager.bookingmanager.exceptions;

public class DoubleBookingException extends Exception {
    public DoubleBookingException(String message) {
        super(message);
    }
}