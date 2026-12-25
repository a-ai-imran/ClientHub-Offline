package com.bookingmanager.bookingmanager.model;

import com.bookingmanager.bookingmanager.interfaces.Payable;

public abstract class Event implements Payable {
    protected int bookingId;
    protected String clientName;
    protected String phone;
    protected String eventType;
    protected String eventDate;
    protected String venue;
    protected double totalAmount;
    protected double paidAmount;
    protected String deliveryStatus;

    public Event() {
        this.bookingId = 0;
        this.totalAmount = 0.0;
        this.paidAmount = 0.0;
    }

    public Event(int bookingId, String clientName, String phone, String eventType,
                 String eventDate, String venue, double totalAmount,
                 double paidAmount, String deliveryStatus) {
        this.bookingId = bookingId;
        this.clientName = clientName;
        this.phone = phone;
        this.eventType = eventType;
        this.eventDate = eventDate;
        this.venue = venue;
        this.totalAmount = totalAmount;
        this.paidAmount = paidAmount;
        this.deliveryStatus = deliveryStatus;
    }

    public abstract String getPackageNote();

    @Override
    public double getDueAmount() {
        double dueAmount = this.totalAmount - this.paidAmount;
        if (dueAmount < 0.0) {
            return 0.0;
        } else {
            return dueAmount;
        }
    }

    @Override
    public String getPaymentStatus() {
        if (this.paidAmount >= this.totalAmount) {
            return "Paid";
        } else if (this.paidAmount > 0.0) {
            return "Partial";
        } else {
            return "Unpaid";
        }
    }

    public int getBookingId() {
        return this.bookingId;
    }

    public void setBookingId(int bookingId) {
        this.bookingId = bookingId;
    }

    public String getClientName() {
        return this.clientName;
    }

    public void setClientName(String clientName) {
        this.clientName = clientName;
    }

    public String getPhone() {
        return this.phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEventType() {
        return this.eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getEventDate() {
        return this.eventDate;
    }

    public void setEventDate(String eventDate) {
        this.eventDate = eventDate;
    }

    public String getVenue() {
        return this.venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public double getTotalAmount() {
        return this.totalAmount;
    }

    public void setTotalAmount(double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public double getPaidAmount() {
        return this.paidAmount;
    }

    public void setPaidAmount(double paidAmount) {
        this.paidAmount = paidAmount;
    }

    public String getDeliveryStatus() {
        return this.deliveryStatus;
    }

    public void setDeliveryStatus(String deliveryStatus) {
        this.deliveryStatus = deliveryStatus;
    }
}