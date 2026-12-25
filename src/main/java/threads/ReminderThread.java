package com.bookingmanager.bookingmanager.threads;

import com.bookingmanager.bookingmanager.database.BookingDAO;
import com.bookingmanager.bookingmanager.model.Event;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class ReminderThread extends Thread {
    private final BookingDAO bookingDAO;
    private final JLabel notificationLabel;

    public ReminderThread(BookingDAO bookingDAO, JLabel notificationLabel) {
        this.bookingDAO = bookingDAO;
        this.notificationLabel = notificationLabel;
        setDaemon(true);
    }

    public BookingDAO getBookingDAO() {
        return this.bookingDAO;
    }

    public JLabel getNotificationLabel() {
        return this.notificationLabel;
    }

    @Override
    public void run() {
        while (true) {
            try {
                List<Event> bookingsList = this.bookingDAO.getAllBookings();
                LocalDate currentDate = LocalDate.now();

                String alertMessage = "All systems normal. No urgent deadlines today.";
                long dueClientCount = 0;
                double totalDueAmount = 0.0;

                for (Event eventItem : bookingsList) {
                    if (eventItem.getDueAmount() > 0) {
                        dueClientCount++;
                        totalDueAmount += eventItem.getDueAmount();
                    }

                    try {
                        LocalDate eventDate = LocalDate.parse(eventItem.getEventDate());
                        long daysRemaining = ChronoUnit.DAYS.between(currentDate, eventDate);

                        if (daysRemaining == 0) {
                            alertMessage = "⚠️ URGENT: '" + eventItem.getClientName() + "' (" + eventItem.getEventType() + ") deadline is TODAY!";
                            break;
                        } else if (daysRemaining > 0 && daysRemaining <= 2) {
                            alertMessage = "⏰ Upcoming: '" + eventItem.getClientName() + "' (" + eventItem.getEventType() + ") deadline in " + daysRemaining + " day(s).";
                        }
                    } catch (Exception ignored) {
                    }
                }

                if (alertMessage.startsWith("All systems normal") && dueClientCount > 0) {
                    alertMessage = "⚡ Active Dues: " + dueClientCount + " client(s) have a total remaining due of " + String.format("%.0f", totalDueAmount) + " BDT.";
                }

                final String finalAlertMessage = alertMessage;
                SwingUtilities.invokeLater(() -> {
                    if (this.notificationLabel != null) {
                        this.notificationLabel.setText(finalAlertMessage);
                    }
                });

                Thread.sleep(10000);
            } catch (InterruptedException interruptedEx) {
                break;
            } catch (Exception generalEx) {
                SwingUtilities.invokeLater(() -> {
                    if (this.notificationLabel != null) {
                        this.notificationLabel.setText("System operational. Live scanning active.");
                    }
                });
                try {
                    Thread.sleep(10000);
                } catch (InterruptedException sleepInterruptedEx) {
                    break;
                }
            }
        }
    }
}