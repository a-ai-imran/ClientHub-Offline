package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.model.Event;
import com.bookingmanager.bookingmanager.database.DatabaseHelper;
import java.sql.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.function.Consumer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/** Compact month view of saved booking dates; free-date picking is opt-in. */
final class BookingCalendarPanel extends JPanel {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
    private static final String[] WEEKDAYS = {"Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"};

    private final boolean dark;
    private final boolean showCounts;
    private boolean availabilityKnown;
    private final JPanel legendHolder = new JPanel(new CardLayout());
    private final JComboBox<YearMonth> monthChoice = new JComboBox<>();
    private boolean updatingMonth;
    private final JPanel dates = new JPanel(new GridLayout(6, 7, 2, 2));
    private Map<LocalDate, Integer> byDate = Map.of();
    private YearMonth month = YearMonth.now();
    private Consumer<LocalDate> dateSelectionHandler;
    private LocalDate allowedExistingDate;

    BookingCalendarPanel(boolean dark) { this(dark, true); }

    BookingCalendarPanel(boolean dark, boolean showCounts) {
        super(new BorderLayout());
        this.dark = dark;
        this.showCounts = showCounts;
        this.availabilityKnown = showCounts;
        setOpaque(false);
        setAlignmentX(Component.LEFT_ALIGNMENT);
        setPreferredSize(new Dimension(196, 174));
        setMinimumSize(new Dimension(160, 174));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 174));

        JPanel card = GlassTheme.hoverPanel(dark, new BorderLayout(0, 3), 7, 8, 5, 8,.72f);
        JPanel top = new JPanel(new BorderLayout(0, 2));
        top.setOpaque(false);
        top.add(label(showCounts ? "BOOKING CALENDAR" : "BOOKING AVAILABILITY", 10, true), BorderLayout.NORTH);

        JPanel monthRow = new JPanel(new BorderLayout(3, 0));
        monthRow.setOpaque(false);
        JButton previous = navigation("‹", "Previous month", -1);
        JButton next = navigation("›", "Next month", 1);
        monthChoice.setFont(new Font("SansSerif",Font.BOLD,11));
        GlassTheme.styleCombo(monthChoice,dark);
        monthChoice.setPreferredSize(new Dimension(100,22));
        monthChoice.setMaximumRowCount(8);
        monthChoice.getAccessibleContext().setAccessibleName("Select calendar month");
        monthChoice.setToolTipText("Choose month");
        monthChoice.setRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){
                super.getListCellRendererComponent(list,value,index,selected,focus);
                if(value instanceof YearMonth ym)setText(ym.format(MONTH));
                setHorizontalAlignment(SwingConstants.CENTER);
                return this;
            }
        });
        monthChoice.addActionListener(e->{
            if(updatingMonth)return;
            YearMonth selection=(YearMonth)monthChoice.getSelectedItem();
            if(selection!=null&&!selection.equals(month)){month=selection;refreshMonth();}
        });
        monthRow.add(previous, BorderLayout.WEST);
        monthRow.add(monthChoice, BorderLayout.CENTER);
        monthRow.add(next, BorderLayout.EAST);
        top.add(monthRow, BorderLayout.CENTER);
        card.add(top, BorderLayout.NORTH);

        JPanel weekAndDates = new JPanel(new BorderLayout(0, 2));
        weekAndDates.setOpaque(false);
        JPanel weekdays = new JPanel(new GridLayout(1, 7, 2, 0));
        weekdays.setOpaque(false);
        for (String weekday : WEEKDAYS) {
            JLabel day = label(weekday, 9, true);
            day.setHorizontalAlignment(SwingConstants.CENTER);
            weekdays.add(day);
        }
        dates.setOpaque(false);
        weekAndDates.add(weekdays, BorderLayout.NORTH);
        weekAndDates.add(dates, BorderLayout.CENTER);
        card.add(weekAndDates, BorderLayout.CENTER);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        legend.setOpaque(false);
        legend.add(legendItem("Booked", bookedColor()));
        legend.add(legendItem("Free", freeColor()));
        legendHolder.setOpaque(false);
        legendHolder.add(legend, "known");
        JLabel unavailable = label("Availability unavailable", 9, false);
        unavailable.setHorizontalAlignment(SwingConstants.CENTER);
        legendHolder.add(unavailable, "unknown");
        card.add(legendHolder, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        refreshMonth();
    }

    private JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
        label.setForeground(bold ? GlassTheme.ink(dark) : GlassTheme.muted(dark));
        return label;
    }

    private JButton navigation(String text, String description, int direction) {
        JButton button = GlassTheme.button(text, dark, "secondary", false, null);
        button.setFont(new Font("SansSerif", Font.BOLD, 15));
        button.setPreferredSize(new Dimension(25, 22));
        button.setMinimumSize(new Dimension(25, 22));
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setBorder(BorderFactory.createEmptyBorder(0, 1, 2, 1));
        button.setToolTipText(description);
        button.getAccessibleContext().setAccessibleName(description);
        button.addActionListener(e -> {
            month = month.plusMonths(direction);
            refreshMonth();
        });
        return button;
    }

    private Color bookedColor() {
        return dark ? new Color(123, 76, 72) : new Color(247, 199, 187);
    }

    private Color freeColor() {
        return dark ? new Color(53, 75, 95) : new Color(215, 231, 245);
    }

    private Color bookedInk() {
        return dark ? new Color(255, 225, 217) : new Color(114, 52, 42);
    }

    private Color freeInk() {
        return dark ? new Color(216, 235, 252) : new Color(46, 80, 116);
    }

    private JLabel legendItem(String name, Color color) {
        JLabel label = label(name, 9, false);
        label.setIcon(new Icon() {
            public int getIconWidth() { return 8; }
            public int getIconHeight() { return 8; }
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                GlassTheme.quality(g);
                g.setColor(color);
                g.fillRoundRect(x, y, 8, 8, 5, 5);
                g.dispose();
            }
        });
        label.setIconTextGap(4);
        return label;
    }

    static Map<LocalDate, List<Event>> indexBookings(List<Event> events) {
        Map<LocalDate, List<Event>> dates = new HashMap<>();
        if (events != null) {
            for (Event event : events) {
                if (event == null || event.getEventDate() == null) continue;
                try {
                    LocalDate date = LocalDate.parse(event.getEventDate().trim());
                    dates.computeIfAbsent(date, ignored -> new ArrayList<>()).add(event);
                } catch (java.time.DateTimeException ignored) {
                    // Invalid legacy dates cannot occupy a calendar day.
                }
            }
        }
        return dates;
    }

    void setBookings(List<Event> events) {
        Map<LocalDate, Integer> count = new HashMap<>();
        indexBookings(events).forEach((date, list) -> count.put(date, list.size()));
        byDate = count;
        availabilityKnown = true;
        refreshMonth();
    }

    /** Client side receives only distinct occupied dates, never booking identities or amounts. */
    static Set<LocalDate> readBookedDates() throws SQLException { return readBookedDates(-1); }

    /** Ignore only the current booking when choosing a replacement date. */
    static Set<LocalDate> readBookedDates(int editingBookingId) throws SQLException {
        Set<LocalDate> result = new HashSet<>();
        try (Connection conn = DatabaseHelper.connect();
             PreparedStatement stmt = conn.prepareStatement("SELECT DISTINCT event_date FROM bookings WHERE booking_id <> ?")) {
            stmt.setInt(1, editingBookingId);
            try (ResultSet rows = stmt.executeQuery()) {
            while (rows.next()) {
                String raw = rows.getString(1);
                if (raw == null) continue;
                try { result.add(LocalDate.parse(raw.trim())); }
                catch (java.time.DateTimeException ignored) {}
            }
            }
        }
        return result;
    }

    void setBookedDates(Collection<LocalDate> bookedDates) {
        if (bookedDates == null) { markUnavailable(); return; }
        Map<LocalDate, Integer> occupied = new HashMap<>();
        for (LocalDate date : bookedDates) if (date != null) occupied.put(date, 1);
        byDate = occupied;
        availabilityKnown = true;
        refreshMonth();
    }

    void markUnavailable() {
        byDate = Map.of();
        availabilityKnown = false;
        refreshMonth();
    }

    /** Enables mouse and keyboard date selection. Existing calendars remain unchanged until configured. */
    void setDateSelectionHandler(Consumer<LocalDate> handler) {
        setDateSelectionHandler(handler, null);
    }

    /** The current booking's original date may be kept on edit, including historical dates. */
    void setDateSelectionHandler(Consumer<LocalDate> handler, LocalDate allowedExistingDate) {
        this.dateSelectionHandler = handler;
        this.allowedExistingDate = allowedExistingDate;
        refreshMonth();
    }

    static boolean selectable(LocalDate date, LocalDate allowedExistingDate, boolean known, boolean occupied) {
        return date != null && known && !occupied
                && (!date.isBefore(LocalDate.now()) || date.equals(allowedExistingDate));
    }

    private boolean canSelect(LocalDate date) {
        return dateSelectionHandler != null && selectable(date, allowedExistingDate,
                availabilityKnown, byDate.getOrDefault(date, 0) > 0);
    }

    private void selectDate(LocalDate date) {
        if (canSelect(date)) dateSelectionHandler.accept(date);
    }

    YearMonth displayedMonth() { return month; }

    void showMonth(YearMonth target) {
        month = Objects.requireNonNull(target);
        refreshMonth();
    }

    private void refreshMonth() {
        SortedSet<YearMonth> choices=new TreeSet<>();
        YearMonth now=YearMonth.now();
        for(int i=-12;i<=24;i++)choices.add(now.plusMonths(i));
        for(LocalDate date:byDate.keySet())choices.add(YearMonth.from(date));
        choices.add(month);choices.add(month.minusMonths(1));choices.add(month.plusMonths(1));
        updatingMonth=true;
        monthChoice.setModel(new DefaultComboBoxModel<>(choices.toArray(YearMonth[]::new)));
        monthChoice.setSelectedItem(month);
        updatingMonth=false;
        ((CardLayout) legendHolder.getLayout()).show(legendHolder, availabilityKnown ? "known" : "unknown");
        dates.removeAll();
        LocalDate first = month.atDay(1);
        int offset = first.getDayOfWeek().getValue() % 7;
        for (int index = 0; index < 42; index++) {
            int day = index - offset + 1;
            if (day < 1 || day > month.lengthOfMonth()) {
                dates.add(new JLabel());
                continue;
            }
            LocalDate date = month.atDay(day);
            dates.add(new DayCell(date, byDate.getOrDefault(date, 0)));
        }
        dates.revalidate();
        dates.repaint();
        revalidate();
        repaint();
    }

    private final class DayCell extends JLabel {
        private final boolean booked;
        private final boolean today;
        private final boolean clickable;

        DayCell(LocalDate date, int count) {
            super(Integer.toString(date.getDayOfMonth()), SwingConstants.CENTER);
            booked = count > 0;
            today = date.equals(LocalDate.now());
            clickable = canSelect(date);
            setFocusable(clickable);
            setOpaque(false);
            setFont(new Font("SansSerif", booked || today ? Font.BOLD : Font.PLAIN, 10));
            setForeground(!availabilityKnown ? GlassTheme.muted(dark) : booked ? bookedInk() : freeInk());
            String state = !availabilityKnown ? "Availability unavailable" : booked ? (showCounts ? count + (count == 1 ? " booking" : " bookings") : "Booked") : "No booking recorded";
            String description = date + " · " + state + (today ? " · Today" : "");
            setToolTipText(description);
            getAccessibleContext().setAccessibleName(description);
            if (clickable) {
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setToolTipText(description + " · Choose this date");
                getAccessibleContext().setAccessibleDescription("Choose date with Enter or Space");
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        if (SwingUtilities.isLeftMouseButton(e)) selectDate(date);
                    }
                });
                getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "choose-date");
                getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "choose-date");
                getActionMap().put("choose-date", new AbstractAction() {
                    @Override public void actionPerformed(ActionEvent e) { selectDate(date); }
                });
                addFocusListener(new FocusAdapter() {
                    @Override public void focusGained(FocusEvent e) { repaint(); }
                    @Override public void focusLost(FocusEvent e) { repaint(); }
                });
            } else if (dateSelectionHandler != null && availabilityKnown && date.isBefore(LocalDate.now()) && !booked) {
                setToolTipText(description + " · Past date");
            }
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            GlassTheme.quality(g);
            g.setColor(!availabilityKnown ? GlassTheme.rule(dark) : booked ? bookedColor() : freeColor());
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 7, 7);
            if (clickable && hasFocus()) {
                g.setColor(GlassTheme.focus(dark));
                g.drawRoundRect(1, 1, Math.max(0, getWidth()-3), Math.max(0, getHeight()-3), 7, 7);
            }
            if (today) {
                g.setColor(dark ? new Color(169, 205, 241) : new Color(63, 102, 169));
                g.fillOval(Math.max(1, getWidth() - 5), 1, 3, 3);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
