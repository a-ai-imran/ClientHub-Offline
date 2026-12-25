package com.bookingmanager.bookingmanager.model;

public class WeddingEvent extends Event {

    public WeddingEvent(int bookingId, String clientName, String phone,
                        String eventDate, String venue, double totalAmount,
                        double paidAmount, String deliveryStatus) {
        super(bookingId, clientName, phone, "Wedding", eventDate,
                venue, totalAmount, paidAmount, deliveryStatus);
    }

    @Override
    public String getPackageNote() {
        return "Full Day Coverage + Cinematography & Album Included";
    }
}