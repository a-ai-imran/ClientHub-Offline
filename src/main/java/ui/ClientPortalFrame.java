package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.database.BookingDAO;
import model.CommercialEvent;
import com.bookingmanager.bookingmanager.model.Event;
import com.bookingmanager.bookingmanager.model.*;
import com.bookingmanager.bookingmanager.util.ReceiptExporter;
import com.formdev.flatlaf.*;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import java.util.List;
import java.sql.SQLException;
import java.time.LocalDate;

public class ClientPortalFrame extends JFrame {
    private static final List<String> SERVICE_SUGGESTIONS = List.of(
            "Wedding Photography", "Event Coverage", "Product Shoot",
            "Portrait Session", "Commercial Video", "UI/UX Design", "Corporate Shoot"
    );

    private final String clientIdentifier;
    private final BookingDAO bookingDAO = new BookingDAO();
    private final BookingDAO.ClientAccount account;
    private final long accountId;
    private final Map<Integer,Integer> rowBookingIds = new HashMap<>();
    private final Map<Integer, String> rowRequestIds = new HashMap<>();
    private boolean darkMode = false;

    private JLabel lblWelcome, lblSummary;
    private DefaultTableModel tableModel;
    private JTable tblBookings;
    private BookingCalendarPanel bookingCalendar;

    public ClientPortalFrame(String clientIdentifier) {
        this.clientIdentifier = (clientIdentifier == null || clientIdentifier.isBlank())
                ? "Client" : clientIdentifier.trim();

        BookingDAO.ClientAccount authenticated=null;
        try{authenticated=bookingDAO.findClientAccount(this.clientIdentifier);}catch(SQLException ignored){}
        this.account=authenticated;this.accountId=authenticated==null?0:authenticated.id();
        setTitle("ClientHub — Client Portal (" + this.clientIdentifier + ")");
        setSize(1240, 720);
        setMinimumSize(new Dimension(980, 620));
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);

        applyTheme();
        initUI();
        loadClientRows();
        refreshSummary();
    }

    private void applyTheme() {
        try {
            UIManager.setLookAndFeel(this.darkMode ? new FlatDarkLaf() : new FlatLightLaf());
            GlassTheme.install(this.darkMode);
        } catch (Exception ignored) {
        }
    }

    private Color bgColor() {
        return GlassTheme.background(this.darkMode);
    }

    private Color cardColor() {
        return GlassTheme.surface(this.darkMode);
    }

    private Color textColor() {
        return GlassTheme.ink(this.darkMode);
    }

    private Color mutedColor() {
        return GlassTheme.muted(this.darkMode);
    }

    private Color accentColor() {
        return GlassTheme.focus(this.darkMode);
    }

    private void initUI() {
        JPanel root = GlassTheme.backdrop(this.darkMode, new BorderLayout(16, 0));
        root.setBackground(bgColor());
        root.setBorder(new EmptyBorder(18, 20, 18, 20));

        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildMainArea(), BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildSidebar() {
        JPanel side = GlassTheme.panel(darkMode, new BorderLayout(0, 14), 17, 12, 16, 12);
        side.setPreferredSize(new Dimension(232, 0));
        side.add(GlassTheme.brand(darkMode, "Client workspace"), BorderLayout.NORTH);

        JPanel nav = new JPanel();
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setOpaque(false);
        nav.add(GlassTheme.section("WORKSPACE", darkMode));

        JButton btnBookings = createNavButton("My Bookings");
        JButton btnRequest = createNavButton("Request Booking");
        JButton btnPay = createNavButton("Pay Due");
        JButton btnRefresh = createNavButton("Refresh");
        JButton btnInvoice = createNavButton("Download Invoice");

        btnBookings.addActionListener(e -> {loadClientRows();refreshSummary();});
        btnRequest.addActionListener(e -> openRequestDialog());
        btnPay.addActionListener(e -> handleClientPayment());
        btnRefresh.addActionListener(e -> {
            loadClientRows();
            refreshSummary();
        });
        btnInvoice.addActionListener(e -> downloadInvoiceAction());

        nav.add(btnBookings);
        nav.add(Box.createVerticalStrut(8));
        nav.add(btnRequest);
        nav.add(Box.createVerticalStrut(8));
        nav.add(btnPay);
        nav.add(Box.createVerticalStrut(8));
        nav.add(btnRefresh);
        nav.add(Box.createVerticalStrut(8));
        nav.add(btnInvoice);
        nav.add(Box.createVerticalStrut(8));
        JButton btnMyProfile = createNavButton("My Profile");
        btnMyProfile.addActionListener(e -> new AccountProfileDialog(this, clientIdentifier, "Client", darkMode).setVisible(true));
        nav.add(btnMyProfile);
        nav.add(Box.createVerticalStrut(15));
        this.bookingCalendar = new BookingCalendarPanel(darkMode, false);
        this.bookingCalendar.setDateSelectionHandler(date->openRequestDialog(date.toString()));
        nav.add(this.bookingCalendar);
        JScrollPane navScroll = new JScrollPane(nav, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        navScroll.setBorder(BorderFactory.createEmptyBorder());
        navScroll.setOpaque(false);
        navScroll.getViewport().setOpaque(false);
        navScroll.getVerticalScrollBar().setUnitIncrement(16);
        side.add(navScroll, BorderLayout.CENTER);

        JButton btnLogout = GlassTheme.button("Logout", darkMode, "danger", true, GlassTheme.icon("logout", darkMode ? new Color(249,175,179) : new Color(139,56,63), 17));
        btnLogout.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45));
        btnLogout.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnLogout.setFocusPainted(false);
        btnLogout.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnLogout.addActionListener(e -> {
            dispose();
            AuthAndClientPortal.showLoginWindow();
        });
        side.add(btnLogout, BorderLayout.SOUTH);

        return side;
    }

    private JButton createNavButton(String text) {
        String key = switch(text) {
            case "Clients Directory" -> "directory";
            case "My Profile" -> "user";
            case "Requests", "Request Booking" -> "requests";
            case "Export CSV", "Download Invoice" -> "export";
            case "My Bookings" -> "calendar";
            case "Pay Due" -> "payment";
            case "Refresh" -> "refresh";
            default -> "directory";
        };
        return GlassTheme.button(text, darkMode,
                text.equals("Clients Directory") || text.equals("My Bookings") ? "primary" : "secondary",
                true, GlassTheme.icon(key, textColor(), 17));
    }

    private JPanel buildMainArea() {
        JPanel main = new JPanel(new BorderLayout(0, 12));
        main.setOpaque(false);

        JPanel header = GlassTheme.panel(darkMode, new BorderLayout(12, 0), 15, 18, 14, 18);

        JPanel titleBox = new JPanel();
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        titleBox.setOpaque(false);

        this.lblWelcome = new JLabel("Welcome, " + this.clientIdentifier);
        this.lblWelcome.setFont(new Font("SansSerif", Font.BOLD, 22));
        this.lblWelcome.setForeground(textColor());

        this.lblSummary = new JLabel("Total Bookings: 0  |  Total Due: 0.00 BDT");
        this.lblSummary.setFont(new Font("SansSerif", Font.PLAIN, 12));
        this.lblSummary.setForeground(mutedColor());

        titleBox.add(this.lblWelcome);
        titleBox.add(Box.createVerticalStrut(3));
        titleBox.add(this.lblSummary);
        header.add(titleBox, BorderLayout.WEST);

        JPanel topActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topActions.setOpaque(false);

        JButton btnRequest = GlassTheme.button("+ Request Booking", darkMode, "primary", false, null);
        btnRequest.setPreferredSize(new Dimension(145, 36));
        btnRequest.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnRequest.setFocusPainted(false);
        btnRequest.addActionListener(e -> openRequestDialog());

        JButton btnPay = GlassTheme.button("Pay Due", darkMode, "secondary", false, null);
        btnPay.setPreferredSize(new Dimension(95, 36));
        btnPay.setFocusPainted(false);
        btnPay.addActionListener(e -> handleClientPayment());

        JButton btnTheme = GlassTheme.button(this.darkMode ? "Light Mode" : "Dark Mode", darkMode, "secondary", false, null);
        btnTheme.setPreferredSize(new Dimension(110, 36));
        btnTheme.setFocusPainted(false);
        btnTheme.addActionListener(e -> {
            this.darkMode = !this.darkMode;
            applyTheme();
            initUI();
            loadClientRows();
            refreshSummary();
            revalidate();
            repaint();
        });

        topActions.add(btnRequest);
        topActions.add(btnPay);
        topActions.add(btnTheme);
        header.add(topActions, BorderLayout.EAST);

        JPanel tableCard = GlassTheme.panel(darkMode, new BorderLayout(0, 12), 16, 16, 14, 16);

        String[] cols = {
                "Booking ID", "Service", "Deadline", "Notes",
                "Total (BDT)", "Paid (BDT)", "Due (BDT)", "Payment", "Milestone"
        };
        this.tableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        this.tblBookings = new JTable(this.tableModel);
        GlassTheme.table(this.tblBookings, darkMode, new int[]{84,150,102,130,100,100,100,88,100}, true);
        this.tblBookings.setDefaultRenderer(Object.class, GlassTheme.renderer(darkMode, 7, 4, 6, 1));

        JScrollPane scroll = GlassTheme.premiumTableScroll(this.tblBookings, darkMode);
        tableCard.add(scroll, BorderLayout.CENTER);

        JLabel tableTitle = new JLabel("My Bookings");
        tableTitle.setFont(new Font("SansSerif", Font.BOLD, 16));
        tableTitle.setForeground(textColor());
        tableCard.add(tableTitle, BorderLayout.NORTH);

        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        bottomBar.setOpaque(false);

        JButton btnPayBottom = GlassTheme.button("Pay Due", darkMode, "secondary", false, null);
        JButton btnInvoice = GlassTheme.button("Download Invoice (PDF)", darkMode, "secondary", false, null);
        btnPayBottom.addActionListener(e -> handleClientPayment());
        btnInvoice.addActionListener(e -> downloadInvoiceAction());

        bottomBar.add(btnPayBottom);
        bottomBar.add(btnInvoice);
        tableCard.add(bottomBar, BorderLayout.SOUTH);

        main.add(header, BorderLayout.NORTH);
        main.add(tableCard, BorderLayout.CENTER);
        return main;
    }

    private void loadClientRows() {
        tableModel.setRowCount(0);rowRequestIds.clear();rowBookingIds.clear();
        if(accountId<=0){refreshAvailability();return;}
        try {
            for(Event ev:bookingDAO.getBookingsForClient(accountId)){
                int idx=tableModel.getRowCount();String review=PaymentRequests.status(accountId,ev.getBookingId());
                String payment="Pending verification".equals(review)?"Review Pending":"Rejected".equals(review)?"Review Rejected":ev.getPaymentStatus();
                tableModel.addRow(new Object[]{"BK-"+ev.getBookingId(),ev.getEventType(),ev.getEventDate(),ev.getVenue(),
                    String.format(Locale.ROOT,"%.2f",ev.getTotalAmount()),String.format(Locale.ROOT,"%.2f",ev.getPaidAmount()),String.format(Locale.ROOT,"%.2f",ev.getDueAmount()),payment,ev.getDeliveryStatus()});
                rowBookingIds.put(idx,ev.getBookingId());
            }
            for(BookingWorkflowManager.PendingRequest req:BookingWorkflowManager.getClientRequests(accountId)){
                int idx=tableModel.getRowCount();
                tableModel.addRow(new Object[]{req.displayId(),req.serviceType,req.eventDate,req.notes,
                    String.format(Locale.ROOT,"%.2f",req.proposedAmount),"0.00","—","Not confirmed",req.status});
                rowRequestIds.put(idx,req.requestId);
            }
        }catch(SQLException ex){GlassDialogs.message(this,"Unable to load bookings",darkMode,ex.getMessage(),true);}
        refreshAvailability();
    }

    private void refreshAvailability() {
        if (bookingCalendar == null) return;
        try { bookingCalendar.setBookedDates(BookingCalendarPanel.readBookedDates()); }
        catch (Exception ex) { bookingCalendar.markUnavailable(); }
    }

    private void refreshSummary() {
        double due=0;for(int row:rowBookingIds.keySet())due+=parseAmount(tableModel.getValueAt(row,6));
        lblSummary.setText(String.format(Locale.ROOT,"Confirmed Bookings: %d  |  Due: %.2f BDT",rowBookingIds.size(),due));
    }

    private Integer selectedBookingId() {
        int view=tblBookings.getSelectedRow();
        if(view<0){GlassDialogs.message(this,"Select a booking",darkMode,"Select a confirmed booking first.",false);return null;}
        Integer id=rowBookingIds.get(tblBookings.convertRowIndexToModel(view));
        if(id==null)GlassDialogs.message(this,"Not confirmed",darkMode,"Payment and invoice are available after Authority approves the booking.",false);
        return id;
    }

    private void handleClientPayment() {
        Integer bookingId=selectedBookingId();if(bookingId==null||accountId<=0)return;
        try {
            Event booking=bookingDAO.getBookingForClient(accountId,bookingId);
            if(booking==null)throw new SQLException("Booking is unavailable for this account.");
            double due=booking.getDueAmount();
            if(due<=0){GlassDialogs.message(this,"Fully paid",darkMode,"No amount remains due.",false);return;}
            if("Pending verification".equals(PaymentRequests.status(accountId,bookingId))){
                GlassDialogs.message(this,"Awaiting review",darkMode,"A payment claim is already awaiting Authority verification.",false);return;
            }
            JComboBox<String> method=new JComboBox<>(new String[]{"bKash","Nagad","Bank Transfer","Cash"});GlassTheme.styleCombo(method,darkMode);
            JTextField amount=new JTextField(String.format(Locale.ROOT,"%.2f",due));
            JTextField reference=new JTextField();reference.putClientProperty("JTextField.placeholderText","Transaction ID / cash note");
            Object[] fields={"Booking: BK-"+bookingId+" · "+booking.getEventType(),"Current due: "+String.format(Locale.ROOT,"%.2f BDT",due),
                "Record an actual payment made outside this app. No money is transferred here.","Payment Method:",method,"Amount (BDT):",amount,"Transaction reference (required except Cash):",reference};
            if(!GlassDialogs.confirm(this,"Submit Payment for Verification",darkMode,"Submit for Review",fields))return;
            double value=Double.parseDouble(amount.getText().trim());
            PaymentRequests.submit(accountId,bookingId,String.valueOf(method.getSelectedItem()),value,reference.getText().trim());
            loadClientRows();refreshSummary();
            GlassDialogs.message(this,"Payment claim submitted",darkMode,"Authority will verify your payment. Your paid balance changes only after approval.",false);
        }catch(Exception ex){GlassDialogs.message(this,"Payment not submitted",darkMode,ex.getMessage(),true);}
    }

    private void openRequestDialog(){openRequestDialog(LocalDate.now().plusDays(1).toString());}
    private void openRequestDialog(String initialDate) {
        if(accountId<=0){GlassDialogs.message(this,"Account unavailable",darkMode,"Please sign in again.",true);return;}
        JTextField name=new JTextField(account.username());
        JTextField phone=new JTextField(account.phone()==null?"":account.phone());
        JComboBox<String> service=new JComboBox<>(SERVICE_SUGGESTIONS.toArray(String[]::new));
        service.setEditable(true);GlassTheme.styleCombo(service,darkMode);
        JTextField venue=new JTextField();venue.putClientProperty("JTextField.placeholderText","Venue / studio");
        BookingDatePicker date=new BookingDatePicker(darkMode,initialDate,-1);
        JTextField total=new JTextField("10000");
        JTextField notes=new JTextField();notes.putClientProperty("JTextField.placeholderText","Extra instructions or requirements");
        Object[] fields={"Your Name:",name,"Phone / WhatsApp:",phone,"Service:",service,"Venue:",venue,"Booking Date:",date,"Proposed Amount (BDT):",total,"Notes:",notes};
        if(!GlassDialogs.confirm(this,"Request New Booking",darkMode,"Submit Request",fields))return;
        try {
            String selectedDate=date.getText();if(selectedDate.isBlank())throw new SQLException("Select a free date on the calendar.");
            String n=name.getText().trim(),tel=phone.getText().trim(),svc=String.valueOf(service.getEditor().getItem()).trim();
            double budget=Double.parseDouble(total.getText().trim());
            String v=venue.getText().trim(),note=notes.getText().trim();
            String combined=v.isBlank()?note:(note.isBlank()?v:"Venue: "+v+" | "+note);
            BookingWorkflowManager.submit(accountId,new BookingWorkflowManager.PendingRequest(n,tel,svc,selectedDate,combined,budget));
            loadClientRows();refreshSummary();
            GlassDialogs.message(this,"Request submitted",darkMode,"Request sent to Authority for approval. The date is not reserved until approved.",false);
        }catch(Exception ex){GlassDialogs.message(this,"Request not submitted",darkMode,ex.getMessage(),true);}
    }

    private void downloadInvoiceAction() {
        Integer id=selectedBookingId();if(id==null||accountId<=0)return;
        try {
            Event actual=bookingDAO.getBookingForClient(accountId,id);
            if(actual==null)throw new SQLException("Booking is unavailable for this account.");
            File file=ReceiptExporter.exportInvoice(actual);
            GlassDialogs.message(this,"Invoice exported",darkMode,file.getAbsolutePath(),false);
            if(Desktop.isDesktopSupported())Desktop.getDesktop().open(file);
        }catch(Exception ex){GlassDialogs.message(this,"PDF export failed",darkMode,ex.getMessage(),true);}
    }

    private double parseAmount(Object val) {
        if (val == null) {
            return 0.0;
        }
        try {
            return Double.parseDouble(val.toString().replaceAll("[^0-9.]", ""));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
}