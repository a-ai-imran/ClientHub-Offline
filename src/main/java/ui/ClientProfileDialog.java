package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.model.Event;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.stream.Collectors;

public class ClientProfileDialog extends JDialog {

    private final boolean darkMode;

    public ClientProfileDialog(JFrame owner, Event clientEvent, List<Event> allBookings, boolean darkMode, Runnable onAddAppointmentRequested) {
        super(owner, "Client Profile — " + clientEvent.getClientName(), true);
        this.darkMode = darkMode;

        setSize(1040, 680);
        setMinimumSize(new Dimension(880, 580));
        setLocationRelativeTo(owner);

        setContentPane(buildContent(clientEvent, allBookings, darkMode, this::dispose, () -> {
            dispose();
            if (onAddAppointmentRequested != null) onAddAppointmentRequested.run();
        }));
    }

    static JPanel buildContent(Event clientEvent, List<Event> allBookings, boolean darkMode,
                               Runnable close, Runnable addAppointment) {
        Color bgMain = GlassTheme.background(darkMode);
        Color panelBg = GlassTheme.surface(darkMode);
        Color borderColor = GlassTheme.rule(darkMode);
        Color textPrimary = GlassTheme.ink(darkMode);
        Color textMuted = GlassTheme.muted(darkMode);
        Color accent = GlassTheme.focus(darkMode);

        List<Event> clientRecords = allBookings.stream()
                .filter(ev -> ev.getClientName().equalsIgnoreCase(clientEvent.getClientName())
                        || (!clientEvent.getPhone().isBlank() && ev.getPhone().equalsIgnoreCase(clientEvent.getPhone())))
                .collect(Collectors.toList());

        int totalCount = clientRecords.size();
        int completedCount = (int) clientRecords.stream()
                .filter(ev -> ev.getDeliveryStatus() != null && ev.getDeliveryStatus().contains("4. Final"))
                .count();
        int dueOrOpenCount = (int) clientRecords.stream()
                .filter(ev -> ev.getDueAmount() > 0)
                .count();

        JPanel root = GlassTheme.backdrop(darkMode, new BorderLayout(14, 14));
        root.setBorder(new EmptyBorder(16, 20, 16, 20));

        // Top Bar
        JPanel topBar = GlassTheme.panel(darkMode, new BorderLayout(), 12, 16, 12, 16);

        JLabel lblTitle = new JLabel("Client Profile");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 22));
        lblTitle.setForeground(textPrimary);

        JButton btnClose = GlassTheme.button("Close", darkMode, "secondary", false, null);
        btnClose.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnClose.setFocusPainted(false);
        btnClose.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnClose.addActionListener(e -> close.run());

        topBar.add(lblTitle, BorderLayout.WEST);
        topBar.add(btnClose, BorderLayout.EAST);
        root.add(topBar, BorderLayout.NORTH);

        // Left Info Column
        JPanel leftPanel = GlassTheme.panel(darkMode, new BorderLayout(0, 14), 18, 16, 18, 16);
        leftPanel.setPreferredSize(new Dimension(280, 0));

        JPanel headerBox = new JPanel();
        headerBox.setLayout(new BoxLayout(headerBox, BoxLayout.Y_AXIS));
        headerBox.setOpaque(false);

        JLabel lblName = new JLabel(clientEvent.getClientName());
        lblName.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblName.setForeground(textPrimary);
        lblName.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblType = new JLabel(totalCount > 1 ? "Returning Client" : "Active Client");
        lblType.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblType.setForeground(accent);
        lblType.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton btnAddAppt = GlassTheme.button("+ Add New Appointment", darkMode, "primary", false, null);
        btnAddAppt.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnAddAppt.setFocusPainted(false);
        btnAddAppt.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btnAddAppt.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnAddAppt.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnAddAppt.addActionListener(e -> addAppointment.run());

        headerBox.add(lblName);
        headerBox.add(Box.createVerticalStrut(4));
        headerBox.add(lblType);
        headerBox.add(Box.createVerticalStrut(14));
        headerBox.add(btnAddAppt);

        JPanel infoRows = new JPanel(new GridLayout(3, 1, 0, 8));
        infoRows.setOpaque(false);
        infoRows.add(createInfoRow(darkMode, "Phone / Contact", clientEvent.getPhone(), bgMain, borderColor, textPrimary, textMuted));
        infoRows.add(createInfoRow(darkMode, "Primary Sector", clientEvent.getEventType(), bgMain, borderColor, textPrimary, textMuted));
        infoRows.add(createInfoRow(darkMode,
                "Latest Notes",
                clientEvent.getVenue() == null || clientEvent.getVenue().isBlank() ? "No notes added" : clientEvent.getVenue(),
                bgMain, borderColor, textPrimary, textMuted
        ));

        leftPanel.add(headerBox, BorderLayout.NORTH);
        leftPanel.add(infoRows, BorderLayout.SOUTH);

        // Right Column (Stats + Tabs)
        JPanel rightPanel = new JPanel(new BorderLayout(0, 12));
        rightPanel.setOpaque(false);

        JPanel statsRow = new JPanel(new GridLayout(1, 3, 12, 0));
        statsRow.setOpaque(false);
        statsRow.setPreferredSize(new Dimension(0, 84));
        statsRow.add(createStatBox(darkMode, String.valueOf(totalCount), "All Bookings", panelBg, borderColor, textPrimary, textMuted));
        statsRow.add(createStatBox(darkMode, String.valueOf(completedCount), "Completed", panelBg, borderColor, textPrimary, textMuted));
        statsRow.add(createStatBox(darkMode, String.valueOf(dueOrOpenCount), "Due / Open", panelBg, borderColor, textPrimary, textMuted));
        rightPanel.add(statsRow, BorderLayout.NORTH);

        JPanel tablePanel = GlassTheme.panel(darkMode, new BorderLayout(), 12, 14, 12, 14);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 12));
        tabs.setForeground(textPrimary);
        tabs.setOpaque(false);
        tabs.putClientProperty("JTabbedPane.tabType", "card");

        String[] apptCols = {"Date", "Service & Notes", "Milestone", "Amount"};
        DefaultTableModel apptModel = new DefaultTableModel(apptCols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        for (Event ev : clientRecords) {
            apptModel.addRow(new Object[]{
                    ev.getEventDate(),
                    ev.getEventType() + (ev.getVenue() != null && !ev.getVenue().isBlank() ? " — " + ev.getVenue() : ""),
                    ev.getDeliveryStatus(),
                    String.format("%.0f BDT", ev.getTotalAmount())
            });
        }
        JTable tblAppt = new JTable(apptModel);
        GlassTheme.table(tblAppt, darkMode, new int[]{99,200,140,100}, false);
        tblAppt.setDefaultRenderer(Object.class, GlassTheme.renderer(darkMode, 2, 3, 3, 1));
        tabs.addTab("Appointments (" + apptModel.getRowCount() + ")", GlassTheme.roundedTableScroll(tblAppt, darkMode));

        String[] invCols = {"Date", "Invoice ID", "Paid", "Due", "Status"};
        DefaultTableModel invModel = new DefaultTableModel(invCols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        for (Event ev : clientRecords) {
            invModel.addRow(new Object[]{
                    ev.getEventDate(),
                    "INV-" + ev.getBookingId(),
                    String.format("%.0f BDT", ev.getPaidAmount()),
                    String.format("%.0f BDT", ev.getDueAmount()),
                    ev.getPaymentStatus()
            });
        }
        JTable tblInv = new JTable(invModel);
        GlassTheme.table(tblInv, darkMode, new int[]{100,100,100,100,92}, false);
        tblInv.setDefaultRenderer(Object.class, GlassTheme.renderer(darkMode, 4, 2, 3, 1));
        tabs.addTab("Invoices (" + invModel.getRowCount() + ")", GlassTheme.roundedTableScroll(tblInv, darkMode));

        tablePanel.add(tabs, BorderLayout.CENTER);
        rightPanel.add(tablePanel, BorderLayout.CENTER);

        root.add(leftPanel, BorderLayout.WEST);
        root.add(rightPanel, BorderLayout.CENTER);
        return root;
    }

    private static JPanel createInfoRow(boolean dark, String labelText, String valueText, Color bg, Color border, Color fgMain, Color fgMuted) {
        JPanel row = GlassTheme.panel(dark, new GridLayout(2, 1, 0, 2), 8, 10, 8, 10);

        JLabel lbl = new JLabel(labelText);
        lbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lbl.setForeground(fgMuted);

        JLabel val = new JLabel(valueText);
        val.setFont(new Font("SansSerif", Font.BOLD, 12));
        val.setForeground(fgMain);

        row.add(lbl);
        row.add(val);
        return row;
    }

    private static JPanel createStatBox(boolean dark, String valueText, String labelText, Color bg, Color border, Color fgMain, Color fgMuted) {
        JPanel box = GlassTheme.panel(dark, new GridLayout(2, 1, 0, 2), 10, 14, 10, 14);

        JLabel num = new JLabel(valueText);
        num.setFont(new Font("SansSerif", Font.BOLD, 20));
        num.setForeground(fgMain);

        JLabel lbl = new JLabel(labelText);
        lbl.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lbl.setForeground(fgMuted);

        box.add(num);
        box.add(lbl);
        return box;
    }

}
