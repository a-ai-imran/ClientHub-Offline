package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.model.Event;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;

/** Booking value by event month (not a cash-flow report by payment date). */
final class MonthlySalesPanel extends JPanel {
    record Totals(int bookings, double value, double paid, double due, int invalidDates) {}
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
    private final boolean dark;
    private final JComboBox<YearMonth> month = new JComboBox<>();
    private final JLabel total, paidLabel, dueLabel, hint, percentLabel;
    private final Pie pie;
    private List<Event> bookings = List.of();
    private boolean refreshing;

    MonthlySalesPanel(boolean dark) {
        super(new BorderLayout()); this.dark=dark;
        setOpaque(false); setAlignmentX(Component.LEFT_ALIGNMENT);
        setPreferredSize(new Dimension(196,174));
        setMinimumSize(new Dimension(160,174));
        setMaximumSize(new Dimension(Integer.MAX_VALUE,178));
        JPanel card=GlassTheme.hoverPanel(dark,new BorderLayout(0,5),9,8,6,8,.72f);
        JPanel head=new JPanel(new BorderLayout(4,0));head.setOpaque(false);
        head.add(line("MONTHLY SALES",10,true),BorderLayout.WEST);
        month.setFont(new Font("SansSerif",Font.PLAIN,11));
        GlassTheme.styleCombo(month,dark);
        month.setPreferredSize(new Dimension(88,25));
        month.setRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> list,Object v,int i,boolean selected,boolean focus){
                super.getListCellRendererComponent(list,v,i,selected,focus);
                if(v instanceof YearMonth ym)setText(ym.format(MONTH));return this;
            }
        });
        head.add(month,BorderLayout.EAST);
        card.add(head,BorderLayout.NORTH);
        JPanel middle=new JPanel(new GridLayout(1,2,3,0));middle.setOpaque(false);
        pie=new Pie();middle.add(pie);
        JPanel values=new JPanel(new GridLayout(3,1,0,0));values.setOpaque(false);
        total=line("0",17,true);values.add(total);
        JLabel unit=line("BDT booked",10,false);values.add(unit);
        percentLabel=line("0% paid",11,true);
        percentLabel.setForeground(dark?new Color(173,201,236):new Color(61,96,141));
        values.add(percentLabel);
        middle.add(values);card.add(middle,BorderLayout.CENTER);
        JPanel foot=new JPanel();foot.setOpaque(false);foot.setLayout(new BoxLayout(foot,BoxLayout.Y_AXIS));
        paidLabel=line("Paid  BDT 0",11,false);dueLabel=line("Due  BDT 0",11,false);
        paidLabel.setIcon(swatch(paidColor()));dueLabel.setIcon(swatch(dueColor()));
        hint=line("By event date · 0 bookings",10,false);
        foot.add(paidLabel);foot.add(Box.createVerticalStrut(2));foot.add(dueLabel);foot.add(Box.createVerticalStrut(4));foot.add(hint);
        card.add(foot,BorderLayout.SOUTH);add(card,BorderLayout.CENTER);
        setToolTipText("Totals for bookings with an event date in the chosen month; paid is cumulative per booking, not payments made in that month.");
        month.addActionListener(e->{if(!refreshing)refreshChart();});
        setBookings(List.of());
    }

    private JLabel line(String text,int size,boolean bold){
        JLabel l=new JLabel(text);l.setFont(new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,size));l.setForeground(bold?GlassTheme.ink(dark):GlassTheme.muted(dark));l.setAlignmentX(Component.LEFT_ALIGNMENT);return l;
    }
    private Color paidColor(){return dark?new Color(132,174,218):new Color(91,138,190);}
    private Color dueColor(){return dark?new Color(189,164,210):new Color(176,151,199);}
    private Icon swatch(Color color){return new Icon(){public int getIconWidth(){return 11;}public int getIconHeight(){return 11;}public void paintIcon(Component c,Graphics g,int x,int y){Graphics2D b=(Graphics2D)g.create();GlassTheme.quality(b);b.setColor(color);b.fillOval(x+1,y+1,9,9);b.dispose();}};}

    void setBookings(List<Event> events) {
        bookings=events==null?List.of():new ArrayList<>(events);
        YearMonth previous=(YearMonth)month.getSelectedItem();
        YearMonth now=YearMonth.now();
        SortedSet<YearMonth> months=new TreeSet<>(Comparator.reverseOrder());
        for(int i=0;i<12;i++)months.add(now.minusMonths(i));
        for(Event e:bookings){YearMonth ym=eventMonth(e);if(ym!=null)months.add(ym);}
        refreshing=true;
        month.setModel(new DefaultComboBoxModel<>(months.toArray(YearMonth[]::new)));
        month.setSelectedItem(previous!=null&&months.contains(previous)?previous:now);
        refreshing=false;refreshChart();
    }
    private static YearMonth eventMonth(Event e){try{return YearMonth.from(LocalDate.parse(e.getEventDate().trim()));}catch(Exception ex){return null;}}
    static Totals totals(List<Event> events, YearMonth target) {
        int n=0,invalid=0;double value=0,paid=0;
        for(Event e:events){
            YearMonth ym=eventMonth(e);
            if(ym==null){invalid++;continue;}
            if(!ym.equals(target))continue;
            double v=e.getTotalAmount(),p=e.getPaidAmount();
            if(!Double.isFinite(v)||!Double.isFinite(p)||v<0)continue;
            n++;value+=v;paid+=Math.max(0,Math.min(v,p));
        }
        return new Totals(n,value,paid,Math.max(0,value-paid),invalid);
    }
    private String money(double d){NumberFormat f=NumberFormat.getNumberInstance(Locale.US);f.setMaximumFractionDigits(0);return "BDT "+f.format(d);}
    private void refreshChart(){
        YearMonth ym=(YearMonth)month.getSelectedItem();if(ym==null)return;
        Totals t=totals(bookings,ym);
        String value=money(t.value()).substring(4);total.setText(value);
        total.setFont(new Font("SansSerif",Font.BOLD,value.length()>8?12:16));total.setToolTipText(money(t.value()));
        percentLabel.setText(t.value()>0?Math.round(100*t.paid()/t.value())+"% paid":"— paid");
        percentLabel.setToolTipText("Percentage of booked value paid");
        paidLabel.setText("Paid  "+money(t.paid()));
        dueLabel.setText("Due  "+money(t.due()));
        hint.setText("By event date · "+t.bookings()+" booking"+(t.bookings()==1?"":"s"));
        hint.setToolTipText(t.invalidDates()>0?t.invalidDates()+" record(s) with invalid dates excluded.":"Grouped by scheduled event date.");
        pie.setTotals(t);
    }
    private final class Pie extends JComponent {
        private Totals totals=new Totals(0,0,0,0,0);
        Pie(){setOpaque(false);setPreferredSize(new Dimension(82,74));setMinimumSize(new Dimension(55,52));}
        void setTotals(Totals t){totals=t;setToolTipText("Paid: "+money(t.paid())+" · Due: "+money(t.due()));repaint();}
        @Override protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();GlassTheme.quality(g);
            int size=Math.min(getWidth()-4,getHeight()-2);
            if(size<24){g.dispose();return;}
            float thickness=Math.max(7f,size*.20f);
            float diameter=size-thickness;
            float x=(getWidth()-diameter)/2f,y=(getHeight()-diameter)/2f;
            g.setStroke(new BasicStroke(thickness,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND));
            g.setColor(dark?new Color(77,91,102):new Color(211,224,235));
            g.draw(new Ellipse2D.Float(x,y,diameter,diameter));
            if(totals.value()>0){
                double ratio=Math.max(0,Math.min(1,totals.paid()/totals.value()));
                if(ratio < 1){g.setColor(dueColor());g.draw(new Ellipse2D.Float(x,y,diameter,diameter));}
                if(ratio >= 1){g.setColor(paidColor());g.draw(new Ellipse2D.Float(x,y,diameter,diameter));}
                else if(ratio>0){g.setColor(paidColor());g.draw(new Arc2D.Double(x,y,diameter,diameter,90,-360*ratio,Arc2D.OPEN));}
            }
            // The percentage is rendered by the adjacent label, never above or inside the ring.
            g.dispose();
        }
    }
}
