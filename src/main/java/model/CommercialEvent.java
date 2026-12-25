package model;

public class CommercialEvent extends com.bookingmanager.bookingmanager.model.Event {

    public CommercialEvent(int bookingId, String clientName, String phone, String eventType,
                           String eventDate, String venue, double totalAmount,
                           double paidAmount, String deliveryStatus) {
        super(bookingId, clientName, phone, eventType, eventDate,
                venue, totalAmount, paidAmount, deliveryStatus);
    }

    @Override
    public String getPackageNote() {
        return "High-Res Retouched Photos + Commercial Usage License";
    }
}