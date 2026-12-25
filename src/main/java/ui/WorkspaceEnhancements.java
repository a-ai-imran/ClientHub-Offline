package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.model.Event;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.stream.Collectors;

public class WorkspaceEnhancements {

    private static final File HISTORY_FILE = new File("reports/payment_history.log");

    // Loads bundled font from /fonts/... if available, otherwise falls back cleanly
    public static Font loadFont(String resourcePath, int style, float size) {
        try (var is = WorkspaceEnhancements.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                Font base = Font.createFont(Font.TRUETYPE_FONT, is);
                return base.deriveFont(style, size);
            }
        } catch (Exception ignored) {
        }

        String[] candidates = {"Inter", "Segoe UI", "JetBrains Mono", "SansSerif"};
        String[] installed = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String candidate : candidates) {
            for (String fontName : installed) {
                if (fontName.equalsIgnoreCase(candidate)) {
                    return new Font(fontName, style, Math.round(size));
                }
            }
        }
        return new Font(Font.SANS_SERIF, style, Math.round(size));
    }

    public static Font uiFont(int style, float size) {
        return loadFont("/fonts/Inter-Regular.ttf", style, size);
    }

    public static void appendPaymentLog(Event event, double addedAmount, double newPaidTotal) {
        try {
            File parent = HISTORY_FILE.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            double remainingDue = Math.max(0.0, event.getTotalAmount() - newPaidTotal);
            String line = String.format(
                    "%s | Project #%d | Client: %s | Added: %.2f BDT | Total Paid: %.2f BDT | Remaining Due: %.2f BDT",
                    LocalDate.now(), event.getBookingId(), event.getClientName(),
                    addedAmount, newPaidTotal, remainingDue
            );
            try (PrintWriter out = new PrintWriter(new FileWriter(HISTORY_FILE, true))) {
                out.println(line);
            }
        } catch (Exception ignored) {
        }
    }

    public static void showPaymentHistoryDialog(JFrame owner, boolean isDarkMode) {
        String content;
        if (!HISTORY_FILE.exists()) {
            content = "No payment history logs recorded yet.\nUse '+ Record Payment' on any project row to log payments.";
        } else {
            try {
                content = Files.readString(HISTORY_FILE.toPath());
                if (content.isBlank()) {
                    content = "Payment history log is currently empty.";
                }
            } catch (Exception ex) {
                content = "Could not read payment history: " + ex.getMessage();
            }
        }

        JTextArea area = new JTextArea(content);
        area.setEditable(false);
        area.setFont(loadFont("/fonts/JetBrainsMono-Regular.ttf", Font.PLAIN, 12));
        area.setBackground(isDarkMode ? new Color(15, 20, 26) : new Color(248, 250, 252));
        area.setForeground(isDarkMode ? new Color(226, 232, 240) : new Color(15, 23, 42));
        area.setBorder(new EmptyBorder(12, 12, 12, 12));

        JScrollPane pane = new JScrollPane(area);
        pane.setPreferredSize(new Dimension(680, 360));

        JOptionPane.showMessageDialog(owner, pane, "Invoice & Payment Receipt History", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showClientProfileDialog(JFrame owner, Event selected, List<Event> allBookings, boolean isDarkMode) {
        String clientPhone = selected.getPhone();
        String clientName = selected.getClientName();

        List<Event> clientProjects = allBookings.stream()
                .filter(e -> e.getClientName().equalsIgnoreCase(clientName)
                        || (!clientPhone.isBlank() && e.getPhone().equalsIgnoreCase(clientPhone)))
                .collect(Collectors.toList());

        double totalContract = 0;
        double totalPaid = 0;
        double totalDue = 0;
        StringBuilder sb = new StringBuilder();

        for (Event ev : clientProjects) {
            totalContract += ev.getTotalAmount();
            totalPaid += ev.getPaidAmount();
            totalDue += ev.getDueAmount();
            sb.append(String.format("• #%d [%s] — Deadline: %s | Total: %.0f | Paid: %.0f | Due: %.0f | %s%n",
                    ev.getBookingId(), ev.getEventType(), ev.getEventDate(),
                    ev.getTotalAmount(), ev.getPaidAmount(), ev.getDueAmount(), ev.getDeliveryStatus()));
        }

        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setPreferredSize(new Dimension(620, 360));

        JLabel header = new JLabel(String.format(
                "<html><b>Client:</b> %s &nbsp;|&nbsp; <b>Phone:</b> %s<br/>" +
                        "<b>Projects:</b> %d &nbsp;|&nbsp; <b>Total Value:</b> %.0f BDT &nbsp;|&nbsp; " +
                        "<b>Paid:</b> %.0f BDT &nbsp;|&nbsp; <b>Due:</b> %.0f BDT</html>",
                clientName, clientPhone, clientProjects.size(), totalContract, totalPaid, totalDue
        ));
        header.setFont(uiFont(Font.PLAIN, 13));

        JTextArea historyArea = new JTextArea(sb.toString());
        historyArea.setEditable(false);
        historyArea.setFont(uiFont(Font.PLAIN, 12));
        historyArea.setBackground(isDarkMode ? new Color(15, 20, 26) : new Color(248, 250, 252));
        historyArea.setForeground(isDarkMode ? Color.WHITE : new Color(15, 23, 42));
        historyArea.setBorder(new EmptyBorder(10, 10, 10, 10));

        JTextArea notesArea = new JTextArea(selected.getVenue() == null ? "" : selected.getVenue());
        notesArea.setRows(3);
        notesArea.setFont(uiFont(Font.PLAIN, 12));
        notesArea.setBorder(BorderFactory.createTitledBorder("Quick Client / Project Notes"));

        panel.add(header, BorderLayout.NORTH);
        panel.add(new JScrollPane(historyArea), BorderLayout.CENTER);
        panel.add(new JScrollPane(notesArea), BorderLayout.SOUTH);

        JOptionPane.showMessageDialog(owner, panel, "Client Profile & Project Summary", JOptionPane.PLAIN_MESSAGE);
    }

    public static void showTimelineDialog(JFrame owner, List<Event> bookings, boolean isDarkMode) {
        LocalDate today = LocalDate.now();
        LocalDate in7Days = today.plusDays(7);
        LocalDate in30Days = today.plusDays(30);

        StringBuilder next7 = new StringBuilder("=== NEXT 7 DAYS (URGENT) ===\n");
        StringBuilder next30 = new StringBuilder("\n=== NEXT 8 TO 30 DAYS ===\n");
        int count7 = 0;
        int count30 = 0;

        for (Event ev : bookings) {
            try {
                LocalDate deadline = LocalDate.parse(ev.getEventDate().trim());
                if (!deadline.isBefore(today) && !deadline.isAfter(in7Days)) {
                    count7++;
                    next7.append(String.format("• %s — %s (%s) | Due: %.0f BDT | %s%n",
                            deadline, ev.getClientName(), ev.getEventType(), ev.getDueAmount(), ev.getDeliveryStatus()));
                } else if (deadline.isAfter(in7Days) && !deadline.isAfter(in30Days)) {
                    count30++;
                    next30.append(String.format("• %s — %s (%s) | Due: %.0f BDT | %s%n",
                            deadline, ev.getClientName(), ev.getEventType(), ev.getDueAmount(), ev.getDeliveryStatus()));
                }
            } catch (DateTimeParseException ignored) {
            }
        }

        if (count7 == 0) next7.append("No deadlines within the next 7 days.\n");
        if (count30 == 0) next30.append("No deadlines between day 8 and day 30.\n");

        JTextArea textArea = new JTextArea(next7.toString() + next30.toString());
        textArea.setEditable(false);
        textArea.setFont(uiFont(Font.PLAIN, 12));
        textArea.setBackground(isDarkMode ? new Color(15, 20, 26) : new Color(248, 250, 252));
        textArea.setForeground(isDarkMode ? new Color(226, 232, 240) : new Color(15, 23, 42));
        textArea.setBorder(new EmptyBorder(12, 12, 12, 12));

        JScrollPane scroll = new JScrollPane(textArea);
        scroll.setPreferredSize(new Dimension(640, 360));

        JOptionPane.showMessageDialog(owner, scroll, "Upcoming Deadlines & Dues Timeline (7d / 30d)", JOptionPane.INFORMATION_MESSAGE);
    }
}