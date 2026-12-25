package com.bookingmanager.bookingmanager.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Set;

/** A date-only control for booking creation/edit, backed by real local availability. */
final class BookingDatePicker extends JPanel {
    private final boolean dark;
    private final int editingBookingId;
    private final LocalDate originalDate;
    private final JLabel value = new JLabel();
    private final JButton choose;
    private Set<LocalDate> occupied = Set.of();
    private boolean known;
    private LocalDate selected;

    BookingDatePicker(boolean dark, String initialDate, int editingBookingId) {
        super(new BorderLayout(6,0));
        this.dark=dark;
        this.editingBookingId=editingBookingId;
        originalDate=editingBookingId>=0 ? parse(initialDate) : null;
        setOpaque(false);
        JPanel dateSurface=GlassTheme.panel(dark,new BorderLayout(),4,11,2,8);
        value.setFont(new Font("SansSerif",Font.PLAIN,12));
        value.setForeground(GlassTheme.ink(dark));
        value.setPreferredSize(new Dimension(132,20));
        value.getAccessibleContext().setAccessibleName("Selected booking date");
        dateSurface.add(value,BorderLayout.CENTER);
        choose=GlassTheme.button("Choose date",dark,"secondary",false,GlassTheme.icon("calendar",GlassTheme.ink(dark),13));
        choose.setPreferredSize(new Dimension(126,35));
        choose.setToolTipText("Select a free date from the booking calendar");
        choose.addActionListener(e -> openPicker());
        add(dateSurface,BorderLayout.CENTER);
        add(choose,BorderLayout.EAST);
        setPreferredSize(new Dimension(265,39));
        setMinimumSize(new Dimension(236,39));
        refreshAvailability();
        setText(initialDate);
    }

    private static LocalDate parse(String text) {
        if(text==null || text.isBlank()) return null;
        try { return LocalDate.parse(text.trim()); }
        catch(DateTimeException ex) { return null; }
    }

    private boolean valid(LocalDate date) {
        return date!=null && BookingCalendarPanel.selectable(date,originalDate,known,occupied.contains(date));
    }

    /** Revalidates against SQLite when saving, so an occupied date can never be returned as free. */
    String getText() {
        refreshAvailability();
        if(!valid(selected)) {
            selected=null;
            updateDisplay();
            return "";
        }
        return selected.toString();
    }

    void setText(String isoDate) {
        LocalDate date=parse(isoDate);
        selected=valid(date)?date:null;
        updateDisplay();
    }

    private void refreshAvailability() {
        try {
            occupied=BookingCalendarPanel.readBookedDates(editingBookingId);
            known=true;
        } catch(SQLException ex) {
            occupied=Set.of();
            known=false;
        }
        updateDisplay();
    }

    private void updateDisplay() {
        if(!known) {
            value.setText("Availability unavailable");
            value.setForeground(GlassTheme.muted(dark));
        } else if(valid(selected)) {
            value.setText(selected.toString());
            value.setForeground(GlassTheme.ink(dark));
        } else {
            value.setText("Choose a free date");
            value.setForeground(GlassTheme.muted(dark));
        }
    }

    private void openPicker() {
        // Each opening reads the current distinct dates and fails closed on SQL errors.
        refreshAvailability();
        BookingCalendarPanel calendar=new BookingCalendarPanel(dark,false);
        calendar.setPreferredSize(new Dimension(324,250));
        calendar.setMinimumSize(new Dimension(280,220));
        calendar.setMaximumSize(new Dimension(Integer.MAX_VALUE,Integer.MAX_VALUE));
        LocalDate initial=selected!=null?selected:(originalDate!=null?originalDate:LocalDate.now());
        calendar.showMonth(YearMonth.from(initial));
        if(known) calendar.setBookedDates(occupied); else calendar.markUnavailable();

        Window owner=SwingUtilities.getWindowAncestor(this);
        JDialog dialog=new JDialog(owner,"Select booking date",Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root=GlassTheme.backdrop(dark,new BorderLayout(0,10));
        root.setBorder(new EmptyBorder(15,15,15,15));
        JLabel heading=new JLabel("Select an available date");
        heading.setFont(new Font("SansSerif",Font.BOLD,16));
        heading.setForeground(GlassTheme.ink(dark));
        root.add(heading,BorderLayout.NORTH);
        root.add(calendar,BorderLayout.CENTER);
        JPanel footer=new JPanel(new BorderLayout(10,0));
        footer.setOpaque(false);
        JLabel hint=new JLabel(known ? "Choose a free day (today or later)." : "Could not read booking availability.");
        hint.setFont(new Font("SansSerif",Font.PLAIN,11));
        hint.setForeground(GlassTheme.muted(dark));
        footer.add(hint,BorderLayout.CENTER);
        JButton cancel=GlassTheme.button("Cancel",dark,"secondary",false,null);
        cancel.setPreferredSize(new Dimension(90,35));
        cancel.addActionListener(e->dialog.dispose());
        footer.add(cancel,BorderLayout.EAST);
        root.add(footer,BorderLayout.SOUTH);
        calendar.setDateSelectionHandler(date -> {
            refreshAvailability();
            if(!valid(date)) {
                if(known)calendar.setBookedDates(occupied);else calendar.markUnavailable();
                hint.setText(known?"That date is now unavailable.":"Could not read booking availability.");
                return;
            }
            selected=date;
            updateDisplay();
            dialog.dispose();
        },originalDate);
        dialog.setContentPane(root);
        dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(330,315));
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }
}
