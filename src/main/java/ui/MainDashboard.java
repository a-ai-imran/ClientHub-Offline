package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.database.BookingDAO;
import com.bookingmanager.bookingmanager.exceptions.*;
import model.CommercialEvent;
import com.bookingmanager.bookingmanager.model.Event;
import com.bookingmanager.bookingmanager.model.*;
import com.bookingmanager.bookingmanager.threads.ReminderThread;
import com.bookingmanager.bookingmanager.util.ReceiptExporter;
import com.formdev.flatlaf.*;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.sql.SQLException;
import java.util.*;
import java.util.List;

public class MainDashboard extends JFrame {
    private final BookingDAO bookingDAO = new BookingDAO();
    private final String authorityUsername;
    private MonthlySalesPanel monthlySales;
    private BookingCalendarPanel bookingCalendar;
    private ReminderThread reminderThread;
    private List<Event> cachedBookings = new ArrayList<>();
    private int selectedBookingId = -1;
    private String paymentFilter = "ALL";
    private boolean darkMode = false;

    private JPanel rootPanel;
    private JLabel lblAlert, lblQueue, lblTicker;
    private JButton btnRequests, btnTheme;
    private JTextField txtSearch, txtTableSearch;
    private JComboBox<String> cmbFilter;
    private JTable bookingTable;
    private DefaultTableModel tableModel;

    public MainDashboard() { this("admin"); }

    public MainDashboard(String authorityUsername) {
        this.authorityUsername = authorityUsername == null || authorityUsername.isBlank() ? "admin" : authorityUsername.trim();
        setTitle("ClientHub — Workspace");
        setSize(1420, 860);
        setMinimumSize(new Dimension(1150, 720));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        applyTheme();
        initUI();
        setupShortcut();
        loadData();
        this.reminderThread = new ReminderThread(this.bookingDAO, createTickerLabel());
        this.reminderThread.start();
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
        this.rootPanel = GlassTheme.backdrop(this.darkMode, new BorderLayout(16, 0));
        this.rootPanel.setBackground(bgColor());
        this.rootPanel.setBorder(new EmptyBorder(18, 20, 18, 20));

        JPanel rightColumn = new JPanel(new BorderLayout(0, 12));
        rightColumn.setOpaque(false);
        rightColumn.add(buildHeader(), BorderLayout.NORTH);
        rightColumn.add(buildWorkspace(), BorderLayout.CENTER);

        this.rootPanel.add(buildSidebar(), BorderLayout.WEST);
        this.rootPanel.add(rightColumn, BorderLayout.CENTER);
        setContentPane(this.rootPanel);
    }

    private JPanel buildSidebar() {
        JPanel side = GlassTheme.panel(darkMode, new BorderLayout(0, 14), 17, 12, 16, 12);
        side.setPreferredSize(new Dimension(232, 0));
        side.add(GlassTheme.brand(darkMode, "Authority workspace"), BorderLayout.NORTH);

        JPanel nav = new JPanel();
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setOpaque(false);
        nav.add(GlassTheme.section("WORKSPACE", darkMode));

        JButton btnClients = createMenuButton("Clients Directory");
        btnClients.addActionListener(e -> {
            this.paymentFilter = "ALL";
            this.cmbFilter.setSelectedItem("ALL");
            applyFilters();
        });

        this.btnRequests = createMenuButton("Requests");
        this.btnRequests.addActionListener(e -> openRequests());

        JButton btnCsv = createMenuButton("Export CSV");
        btnCsv.addActionListener(e -> exportCSV());

        nav.add(btnClients);
        nav.add(Box.createVerticalStrut(8));
        nav.add(this.btnRequests);
        nav.add(Box.createVerticalStrut(8));
        nav.add(btnCsv);
        nav.add(Box.createVerticalStrut(8));
        JButton btnMyProfile = createMenuButton("My Profile");
        btnMyProfile.addActionListener(e -> new AccountProfileDialog(this, authorityUsername, "Authority", darkMode).setVisible(true));
        nav.add(btnMyProfile);
        nav.add(Box.createVerticalStrut(8));
        JButton btnBackup = createMenuButton("Backup & Restore");
        btnBackup.addActionListener(e -> DatabaseBackupDialog.show(this, darkMode, () -> {
            dispose();
            AuthAndClientPortal.showLoginWindow();
        }));
        nav.add(btnBackup);
        nav.add(Box.createVerticalStrut(15));
        this.monthlySales = new MonthlySalesPanel(darkMode);
        nav.add(this.monthlySales);
        nav.add(Box.createVerticalStrut(8));
        this.bookingCalendar = new BookingCalendarPanel(darkMode);
        this.bookingCalendar.setDateSelectionHandler(date->openEditor(null,date.toString()));
        nav.add(this.bookingCalendar);
        JScrollPane navigationScroll = new JScrollPane(nav, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        navigationScroll.setBorder(BorderFactory.createEmptyBorder());
        navigationScroll.setOpaque(false); navigationScroll.getViewport().setOpaque(false);
        navigationScroll.getVerticalScrollBar().setUnitIncrement(16);
        side.add(navigationScroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel();
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setOpaque(false);

        this.lblAlert = new JLabel("<html>No new alerts.</html>");
        this.lblAlert.setFont(new Font("SansSerif", Font.PLAIN, 12));
        this.lblAlert.setForeground(textColor());

        JPanel alertBox = GlassTheme.hoverPanel(darkMode, new BorderLayout(0, 4), 10, 10, 10, 10);
        alertBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        alertBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));

        JLabel lblAlertTitle = new JLabel("Notification Alert");
        lblAlertTitle.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblAlertTitle.setForeground(accentColor());
        alertBox.add(lblAlertTitle, BorderLayout.NORTH);
        alertBox.add(this.lblAlert, BorderLayout.CENTER);
        alertBox.setCursor(new Cursor(Cursor.HAND_CURSOR));
        alertBox.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                openRequests();
            }
        });

        this.lblQueue = new JLabel("<html>No pending requests.</html>");
        this.lblQueue.setFont(new Font("SansSerif", Font.PLAIN, 12));
        this.lblQueue.setForeground(mutedColor());

        JPanel queueBox = GlassTheme.hoverPanel(darkMode, new BorderLayout(0, 4), 10, 10, 10, 10);
        queueBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        queueBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));

        JLabel lblQueueTitle = new JLabel("Live Queue");
        lblQueueTitle.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblQueueTitle.setForeground(accentColor());
        queueBox.add(lblQueueTitle, BorderLayout.NORTH);
        queueBox.add(this.lblQueue, BorderLayout.CENTER);

        JButton btnLogout = GlassTheme.button("Logout / Switch", darkMode, "danger", true, GlassTheme.icon("logout", darkMode ? new Color(249,175,179) : new Color(139,56,63), 17));
        btnLogout.setPreferredSize(new Dimension(190, 45));
        btnLogout.setHorizontalAlignment(SwingConstants.LEFT);
        btnLogout.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnLogout.setFocusPainted(false);
        btnLogout.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnLogout.addActionListener(e -> logout());

        JPanel logoutWrap = new JPanel(new BorderLayout());
        logoutWrap.setOpaque(false);
        logoutWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        logoutWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45));
        logoutWrap.add(btnLogout, BorderLayout.CENTER);

        bottom.add(alertBox);
        bottom.add(Box.createVerticalStrut(8));
        bottom.add(queueBox);
        bottom.add(Box.createVerticalStrut(8));
        bottom.add(logoutWrap);
        side.add(bottom, BorderLayout.SOUTH);

        return side;
    }

    private JButton createMenuButton(String text) {
        String key = switch(text) {
            case "Clients Directory" -> "directory";
            case "My Profile" -> "user";
            case "Requests", "Request Booking" -> "requests";
            case "Export CSV", "Download Invoice", "Backup & Restore" -> "export";
            case "My Bookings" -> "calendar";
            case "Pay Due" -> "payment";
            case "Refresh" -> "refresh";
            default -> "directory";
        };
        return GlassTheme.button(text, darkMode,
                text.equals("Clients Directory") || text.equals("My Bookings") ? "primary" : "secondary",
                true, GlassTheme.icon(key, textColor(), 17));
    }

    private JPanel buildHeader() {
        JPanel header = GlassTheme.panel(darkMode, new BorderLayout(12, 0), 15, 18, 14, 18);

        JPanel titleBox = new JPanel(new BorderLayout(0, 5));
        titleBox.setOpaque(false);
        JLabel lblWelcome = new JLabel("Authority Dashboard");
        lblWelcome.setFont(new Font("SansSerif", Font.BOLD, 22));
        lblWelcome.setForeground(textColor());

        this.lblTicker = GlassTheme.noticeStrip(darkMode, "Synchronizing deadlines and payment status...");
        titleBox.add(lblWelcome, BorderLayout.NORTH);
        titleBox.add(this.lblTicker, BorderLayout.CENTER);
        header.add(titleBox, BorderLayout.CENTER);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controls.setOpaque(false);

        this.txtSearch = GlassTheme.searchField(darkMode, "Search client, service... (Ctrl+F)");
        this.txtSearch.putClientProperty("JTextField.placeholderText", "Search client, service... (Ctrl+F)");
        this.txtSearch.setPreferredSize(new Dimension(220, 36));
        this.txtSearch.addActionListener(e -> applyFilters());

        JButton btnAdd = GlassTheme.button("+ New Client", darkMode, "primary", false, null);
        btnAdd.setPreferredSize(new Dimension(132, 38));
        btnAdd.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnAdd.setFocusPainted(false);
        btnAdd.addActionListener(e -> openEditor(null));

        this.btnTheme = GlassTheme.button(this.darkMode ? "Light Mode" : "Dark Mode", darkMode, "secondary", false, null);
        this.btnTheme.setPreferredSize(new Dimension(110, 36));
        this.btnTheme.setFocusPainted(false);
        this.btnTheme.addActionListener(e -> {
            this.darkMode = !this.darkMode;
            applyTheme();
            initUI();
            setupShortcut();
            loadData();
            revalidate();
            repaint();
        });

        controls.add(this.txtSearch);
        controls.add(btnAdd);
        controls.add(this.btnTheme);
        header.add(controls, BorderLayout.EAST);

        return header;
    }

    private JPanel buildWorkspace() {
        JPanel panel = GlassTheme.panel(darkMode, new BorderLayout(0, 12), 16, 16, 14, 16);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel lblTitle = new JLabel("Clients Directory");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 16));
        lblTitle.setForeground(textColor());
        top.add(lblTitle, BorderLayout.WEST);

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filters.setOpaque(false);

        this.txtTableSearch = GlassTheme.searchField(darkMode, "Filter table...");
        this.txtTableSearch.putClientProperty("JTextField.placeholderText", "Filter table...");
        this.txtTableSearch.setPreferredSize(new Dimension(180, 34));
        this.txtTableSearch.addActionListener(e -> applyFilters());

        this.cmbFilter = GlassTheme.filterCombo(new String[]{"ALL", "PAID", "PARTIAL", "UNPAID"},darkMode);
        this.cmbFilter.setSelectedItem(this.paymentFilter);
        this.cmbFilter.setPreferredSize(new Dimension(115, 34));
        this.cmbFilter.addActionListener(e -> {
            this.paymentFilter = String.valueOf(this.cmbFilter.getSelectedItem());
            applyFilters();
        });

        filters.add(this.txtTableSearch);
        filters.add(this.cmbFilter);
        top.add(filters, BorderLayout.EAST);
        panel.add(top, BorderLayout.NORTH);

        String[] cols = {
                "ID", "Client Name", "Contact Info", "Deadline", "Service",
                "Notes", "Total", "Paid", "Due", "Payment", "Milestone", "Venue"
        };
        this.tableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        this.bookingTable = new JTable(this.tableModel);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(this.tableModel);
        sorter.setComparator(0, Comparator.comparingInt(v -> Integer.parseInt(String.valueOf(v))));
        sorter.setComparator(6, Comparator.comparingDouble(v -> Double.parseDouble(String.valueOf(v))));
        sorter.setComparator(7, Comparator.comparingDouble(v -> Double.parseDouble(String.valueOf(v))));
        sorter.setComparator(8, Comparator.comparingDouble(v -> Double.parseDouble(String.valueOf(v))));
        this.bookingTable.setRowSorter(sorter);
        GlassTheme.table(this.bookingTable, darkMode, new int[]{42,138,116,91,103,106,78,75,75,90,100,106}, true);

        this.bookingTable.setDefaultRenderer(Object.class, GlassTheme.renderer(darkMode, 9, 6, 8, 1));

        this.bookingTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int viewRow = bookingTable.getSelectedRow();
                if (viewRow >= 0) {
                    int modelRow = bookingTable.convertRowIndexToModel(viewRow);
                    selectedBookingId = Integer.parseInt(tableModel.getValueAt(modelRow, 0).toString());
                    if (e.getClickCount() == 2) {
                        openProfile();
                    }
                }
            }
        });

        JScrollPane scroll = GlassTheme.premiumTableScroll(this.bookingTable, darkMode);
        panel.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        footer.setOpaque(false);

        JButton btnProfile = GlassTheme.button("View Profile", darkMode, "secondary", false, null);
        JButton btnEdit = GlassTheme.button("Edit Client", darkMode, "secondary", false, null);
        JButton btnPay = GlassTheme.button("+ Record Payment", darkMode, "primary", false, null);
        JButton btnWa = GlassTheme.button("WhatsApp", darkMode, "secondary", false, null);
        JButton btnPdf = GlassTheme.button("Export PDF", darkMode, "secondary", false, null);
        JButton btnDel = GlassTheme.button("Delete", darkMode, "danger", false, null);

        btnProfile.addActionListener(e -> openProfile());
        btnEdit.addActionListener(e -> {
            Event target = getSelectedEvent();
            if (target == null) {
                showMessage("Select a client row first!", true);
                return;
            }
            openEditor(target);
        });
        btnPay.addActionListener(e -> recordPayment());
        btnWa.addActionListener(e -> sendWhatsApp());
        btnPdf.addActionListener(e -> exportPdf());
        btnDel.addActionListener(e -> deleteBooking());

        footer.add(btnProfile);
        footer.add(btnEdit);
        footer.add(btnPay);
        footer.add(btnWa);
        footer.add(btnPdf);
        footer.add(btnDel);
        panel.add(footer, BorderLayout.SOUTH);

        return panel;
    }

    private JLabel createTickerLabel() {
        return new JLabel() {
            @Override
            public void setText(String text) {
                String clean = text == null ? "" : text.trim();
                super.setText(clean);
                if (lblTicker != null) {
                    lblTicker.setText(clean);
                }
                if (lblAlert != null && !clean.isBlank() && MainDashboard.this.isDisplayable()) {
                    refreshRequestAlerts(clean);
                }
            }
        };
    }

    private Event getSelectedEvent() {
        int view=bookingTable==null?-1:bookingTable.getSelectedRow();
        if(view<0)return null;
        int id=Integer.parseInt(String.valueOf(tableModel.getValueAt(bookingTable.convertRowIndexToModel(view),0)));
        for(Event event:cachedBookings)if(event.getBookingId()==id)return event;
        return null;
    }

    private void openProfile() {
        Event target = getSelectedEvent();
        if (target == null) {
            showMessage("Select a client row first!", true);
            return;
        }
        new ClientProfileDialog(this, target, this.cachedBookings, this.darkMode, () -> openEditor(null)).setVisible(true);
    }

    private void openEditor(Event existing) {openEditor(existing,existing==null?LocalDate.now().plusDays(3).toString():existing.getEventDate());}

    private void openEditor(Event existing,String initialDate) {
        try {
            List<BookingDAO.ClientAccount> accounts=bookingDAO.listClientAccounts();
            JComboBox<Object> accountChoice=new JComboBox<>();
            accountChoice.addItem("Unlinked — Authority only");
            Long oldOwner=existing==null?null:bookingDAO.getBookingOwner(existing.getBookingId());
            for(BookingDAO.ClientAccount account:accounts){accountChoice.addItem(account);if(oldOwner!=null&&oldOwner==account.id())accountChoice.setSelectedItem(account);}
            JTextField name=new JTextField(existing==null?"":existing.getClientName());
            JTextField phone=new JTextField(existing==null?"":existing.getPhone());
            JComboBox<String> type=new JComboBox<>(new String[]{"Web Dev","UI/UX Design","Graphic Design","Video Editing","Wedding Photo","Fashion Photo","Product Photo","Marketing","Consulting"});
            type.setEditable(true);if(existing!=null)type.setSelectedItem(existing.getEventType());
            BookingDatePicker date=new BookingDatePicker(darkMode,initialDate,existing==null?-1:existing.getBookingId());
            JTextField venue=new JTextField(existing==null?"":existing.getVenue());
            JTextField total=new JTextField(existing==null?"15000":String.valueOf(existing.getTotalAmount()));
            JTextField paid=new JTextField(existing==null?"0":String.valueOf(existing.getPaidAmount()));
            JComboBox<String> status=new JComboBox<>(new String[]{"1. Requirement","2. Draft/Wireframe","3. Client Revision","4. Final Handover"});
            if(existing!=null)status.setSelectedItem(existing.getDeliveryStatus());
            accountChoice.addActionListener(e->{if(accountChoice.getSelectedItem() instanceof BookingDAO.ClientAccount a){if(name.getText().isBlank())name.setText(a.username());if(phone.getText().isBlank()&&a.phone()!=null)phone.setText(a.phone());}});
            Object[] fields={"Client Account (verify identity before linking):",accountChoice,
                "Client Name:",name,"Contact Info:",phone,"Service:",type,"Booking Date:",date,"Venue / Notes:",venue,
                "Total (BDT):",total,"Verified Paid (BDT):",paid,"Milestone:",status};
            String title=existing==null?"New Client / Booking":"Edit Booking #"+existing.getBookingId();
            while(GlassDialogs.confirm(this,title,darkMode,existing==null?"Save Client":"Update Client",fields)){
                try {
                    Long accountId=accountChoice.getSelectedItem() instanceof BookingDAO.ClientAccount a?a.id():null;
                    String selectedDate=date.getText();if(selectedDate.isBlank())throw new InvalidAmountException("Select an available date.");
                    double amount=Double.parseDouble(total.getText().trim()),paidAmount=Double.parseDouble(paid.getText().trim());
                    String service=String.valueOf(type.getEditor().getItem()).trim();
                    Event event=new CommercialEvent(existing==null?-1:existing.getBookingId(),name.getText().trim(),phone.getText().trim(),service,selectedDate,venue.getText().trim(),amount,paidAmount,String.valueOf(status.getSelectedItem()));
                    if(existing==null){bookingDAO.addBooking(event,accountId);}else{
                        Long linked=bookingDAO.getBookingOwner(existing.getBookingId());
                        if(linked!=null&&"Pending verification".equals(PaymentRequests.status(linked,existing.getBookingId()))&&(!java.util.Objects.equals(linked,accountId)||Double.compare(paidAmount,existing.getPaidAmount())!=0))
                            throw new SQLException("Resolve the pending payment claim before changing the account or paid balance.");
                        bookingDAO.updateBooking(event,accountId);
                    }
                    loadData();showMessage(existing==null?"Client booking added!":"Booking updated!",false);return;
                }catch(Exception ex){showMessage(ex.getMessage(),true);}
            }
        }catch(Exception ex){showMessage(ex.getMessage(),true);}
    }

    private void recordPayment() {
        Event target=getSelectedEvent();
        if(target==null){showMessage("Select a client row first!",true);return;}
        try {
            if(target.getDueAmount()<=0){showMessage("Already fully paid!",false);return;}
            Long accountId=bookingDAO.getBookingOwner(target.getBookingId());
            if(accountId!=null&&"Pending verification".equals(PaymentRequests.status(accountId,target.getBookingId()))){
                showMessage("Review the pending payment claim in Requests → Payment Requests first.",false);return;
            }
            String input=GlassDialogs.input(this,"Record Verified Payment",darkMode,
                    "Record only a payment you have independently received.\nCurrent due: "+target.getDueAmount()+" BDT",String.valueOf(target.getDueAmount()));
            if(input==null)return;
            double amt=Double.parseDouble(input.trim());
            bookingDAO.recordVerifiedPayment(target.getBookingId(),amt);
            showMessage("Verified payment recorded!",false);loadData();
        }catch(Exception ex){showMessage(ex.getMessage(),true);}
    }

    private void deleteBooking() {
        Event target = getSelectedEvent();
        if (target == null) {
            showMessage("Select a row to delete.", true);
            return;
        }
        boolean confirm=GlassDialogs.confirm(this,"Delete Booking",darkMode,"Delete booking #"+target.getBookingId()+"?");
        if(confirm){
            try {
                this.bookingDAO.deleteBooking(target.getBookingId());
                this.selectedBookingId = -1;
                showMessage("Deleted.", false);
                loadData();
            } catch (Exception ex) {
                showMessage("Delete failed: " + ex.getMessage(), true);
            }
        }
    }

    private void exportPdf() {
        Event target = getSelectedEvent();
        if (target == null) {
            showMessage("Select a client row first!", true);
            return;
        }
        try {
            File file = ReceiptExporter.exportInvoice(target);
            showMessage("PDF exported!", false);
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file);
            }
        } catch (Exception ex) {
            showMessage("PDF failed: " + ex.getMessage(), true);
        }
    }

    private void exportCSV() {
        if (this.cachedBookings.isEmpty()) {
            return;
        }
        try {
            File dir = new File("reports");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File csvFile = new File(dir, "ClientHub_Clients_" + LocalDate.now() + ".csv");
            try (PrintWriter pw = new PrintWriter(new FileWriter(csvFile))) {
                pw.println("ID,Client Name,Contact Info,Deadline,Service,Notes,Total,Paid,Due,Payment,Milestone,Venue");
                for (Event ev : this.cachedBookings) {
                    pw.printf("%d,\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%.2f,%.2f,%.2f,\"%s\",\"%s\",\"%s\"%n",
                            ev.getBookingId(), ev.getClientName(), ev.getPhone(), ev.getEventDate(),
                            ev.getEventType(), ev.getVenue(), ev.getTotalAmount(), ev.getPaidAmount(),
                            ev.getDueAmount(), ev.getPaymentStatus(), ev.getDeliveryStatus(), ev.getVenue());
                }
            }
            showMessage("CSV exported!", false);
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(csvFile);
            }
        } catch (Exception ex) {
            showMessage("CSV failed: " + ex.getMessage(), true);
        }
    }

    private void sendWhatsApp() {
        Event target = getSelectedEvent();
        if (target == null) {
            showMessage("Select a client row first!", true);
            return;
        }
        String phone = target.getPhone().replaceAll("[^0-9]", "");
        if (phone.isEmpty()) {
            return;
        }
        try {
            String msg = String.format("Hi %s, your due for %s is %.0f BDT.", target.getClientName(), target.getEventType(), target.getDueAmount());
            String url = "https://wa.me/" + phone + "?text=" + URLEncoder.encode(msg, StandardCharsets.UTF_8);
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(new URI(url));
            }
        } catch (Exception ignored) {
        }
    }

    @Override public void dispose() {
        if (reminderThread != null) reminderThread.interrupt();
        super.dispose();
    }

    private void logout() {
        boolean confirm=GlassDialogs.confirm(this,"Logout",darkMode,"Logout and switch role?");
        if(confirm){
            dispose();
            AuthAndClientPortal.showLoginWindow();
        }
    }

    private void setupShortcut() {
        this.rootPanel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK), "find");
        this.rootPanel.getActionMap().put("find", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                MainDashboard.this.txtSearch.requestFocusInWindow();
                MainDashboard.this.txtSearch.selectAll();
            }
        });
    }

    private void loadData() {
        try {
            this.cachedBookings = this.bookingDAO.getAllBookings();
            applyFilters();
            if (this.monthlySales != null) this.monthlySales.setBookings(this.cachedBookings);
            if (this.bookingCalendar != null) this.bookingCalendar.setBookings(this.cachedBookings);

            refreshRequestAlerts(lblTicker == null ? "" : lblTicker.getText());
        } catch (Exception ex) {
            showMessage("Load failed: " + ex.getMessage(), true);
        }
    }

    private void openRequests() {
        int choice=GlassDialogs.choose(this,"My Requests",darkMode,"Choose request type","Booking Requests","Payment Requests","Password Reset Requests","Close");
        if(choice==0)BookingWorkflowManager.showAuthorityRequestsDialog(this,bookingDAO,darkMode,this::loadData);
        else if(choice==1)PaymentRequests.showAdminDialog(this,darkMode,this::loadData);
        else if(choice==2)ClientPasswordReset.showAdminDialog(this,darkMode,this::loadData);
        loadData();
    }

    private void refreshRequestAlerts(String fallback) {
        int requests=0,resets=0,payments=0;
        boolean error=false;
        try{requests=BookingWorkflowManager.getPendingRequestSummaries().size();}catch(SQLException ex){error=true;}
        try{resets=ClientPasswordReset.pendingCount();}catch(SQLException ex){error=true;}
        try{payments=PaymentRequests.pendingCount();}catch(SQLException ex){error=true;}
        int total=requests+resets+payments;
        btnRequests.setText(total==0?"Requests":"Requests ("+total+")");
        if(error){lblAlert.setText("<html>Some requests unavailable. Open Requests to review.</html>");}
        else if(total>0){lblAlert.setText("<html><b>"+requests+"</b> booking / <b>"+payments+"</b> payment<br><b>"+resets+"</b> password reset request(s)</html>");}
        else lblAlert.setText("<html>"+(fallback==null||fallback.isBlank()?"No new alerts.":fallback)+"</html>");
        if(total>0)lblQueue.setText("<html>"+requests+" booking / "+payments+" payment<br>"+resets+" password reset pending</html>");
        else lblQueue.setText("<html>No pending requests.</html>");
    }

    private void applyFilters() {
        String q1 = this.txtSearch.getText().trim().toLowerCase();
        String q2 = this.txtTableSearch.getText().trim().toLowerCase();
        String query = !q2.isEmpty() ? q2 : q1;

        this.tableModel.setRowCount(0);
        for (Event ev : this.cachedBookings) {
            String pay = ev.getPaymentStatus() == null ? "" : ev.getPaymentStatus().toUpperCase();
            boolean matchPay = "ALL".equals(this.paymentFilter) || pay.equals(this.paymentFilter);
            boolean matchQuery = query.isEmpty()
                    || ev.getClientName().toLowerCase().contains(query)
                    || ev.getPhone().toLowerCase().contains(query)
                    || ev.getEventType().toLowerCase().contains(query)
                    || (ev.getVenue() != null && ev.getVenue().toLowerCase().contains(query));
            if (matchPay && matchQuery) {
                this.tableModel.addRow(new Object[]{
                        ev.getBookingId(), ev.getClientName(), ev.getPhone(), ev.getEventDate(),
                        ev.getEventType(), ev.getVenue(), ev.getTotalAmount(), ev.getPaidAmount(),
                        ev.getDueAmount(), ev.getPaymentStatus(), ev.getDeliveryStatus(), ev.getVenue()
                });
            }
        }
    }

    private void showMessage(String msg,boolean error){GlassDialogs.message(this,error?"Error":"Notice",darkMode,msg==null?"Operation could not be completed.":msg,error);}
}
