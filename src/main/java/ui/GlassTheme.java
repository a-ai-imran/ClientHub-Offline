package com.bookingmanager.bookingmanager.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.event.*;
import java.awt.geom.Area;

/**
 * Shared, lightweight Java2D glass material for both ClientHub workspaces.
 * The material is painted locally; no live desktop blur or native API is required.
 */
final class GlassTheme {
    private GlassTheme() {}
    // About 120 updates per second on a capable display; Swing may coalesce frames.
    private static final int HOVER_FRAME_MS = 8;
    private static float hoverStep(float current, float target, long elapsedNanos) {
        double elapsedMs = Math.max(0, elapsedNanos) / 1_000_000.0;
        return (float)(target + (current - target) * Math.exp(-elapsedMs / 60.0));
    }
    static Color background(boolean dark) { return dark ? new Color(28,34,40) : new Color(226,232,234); }
    static Color surface(boolean dark) { return dark ? new Color(42,49,55) : new Color(242,246,246); }
    static Color ink(boolean dark) { return dark ? new Color(231,239,241) : new Color(31,42,46); }
    static Color muted(boolean dark) { return dark ? new Color(166,183,191) : new Color(82,100,108); }
    static Color focus(boolean dark) { return dark ? new Color(163,202,218) : new Color(44,80,95); }
    static Color rule(boolean dark) { return dark ? new Color(58,70,78) : new Color(218,226,228); }

    static void install(boolean dark) {
        UIManager.put("Component.arc", 20);
        UIManager.put("Button.arc", 28);
        UIManager.put("TextComponent.arc", 22);
        UIManager.put("Component.focusWidth", 0);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("Component.focusColor", focus(dark));
        UIManager.put("Component.focusedBorderColor", dark ? new Color(105,125,134) : new Color(168,187,194));
        UIManager.put("TabbedPane.underlineColor", focus(dark));
        UIManager.put("TabbedPane.focusColor", focus(dark));
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.gridColor", rule(dark));
        UIManager.put("Table.selectionBackground", dark ? new Color(62,85,97) : new Color(211,228,234));
        UIManager.put("Table.selectionForeground", ink(dark));
    }

    static JPanel backdrop(boolean dark, LayoutManager layout) {
        return new JPanel(layout) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D)graphics.create();
                g.setPaint(new GradientPaint(0, 0, dark ? new Color(37,48,56) : new Color(244,248,247),
                        getWidth(), getHeight(), background(dark)));
                g.fillRect(0,0,getWidth(),getHeight());
                g.dispose();
            }
        };
    }

    static JPanel panel(boolean dark, LayoutManager layout, int top, int left, int bottom, int right) {
        JPanel p = new JPanel(layout) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                quality(g);
                int w=getWidth(), h=getHeight();
                if(w<5 || h<5) {g.dispose(); return;}
                paintNotificationMaterial(g, w, h, dark, 0f, false, true);
                g.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(top,left,bottom+4,right));
        return p;
    }

    /** One material for Notification Alert cards and all interactive buttons. */
    private static void paintNotificationMaterial(Graphics2D g, int w, int h,
                                                  boolean dark, float hover, boolean pressed, boolean showRim) {
        paintNotificationMaterial(g,w,h,dark,hover,pressed,showRim,null,false);
    }

    private static void paintNotificationMaterial(Graphics2D g, int w, int h,
                                                  boolean dark, float hover, boolean pressed, boolean showRim, Point pointer) {
        paintNotificationMaterial(g,w,h,dark,hover,pressed,showRim,pointer,true);
    }

    private static void paintNotificationMaterial(Graphics2D g, int w, int h,
                                                  boolean dark, float hover, boolean pressed, boolean showRim, Point pointer, boolean interactive) {
        if (w < 5 || h < 5) return;
        float k = Math.max(0f, Math.min(1f, hover));
        float inset = interactive ? 3.5f : 1f;
        float y = inset + (pressed ? .65f : 0f);
        float cw = w - (interactive ? 7f : 3f);
        float ch = h - (interactive ? 7.65f : 6f);
        float arc = Math.min(23f, ch);
        if(cw<=0 || ch<=0)return;
        // Exact Notification Alert base silhouette and frosted rim.
        for (int i = 5; i > 0; i--) {
            int alpha = dark ? 8 : 5;
            g.setColor(new Color(22,35,40,alpha));
            if(interactive) {
                float grow=i*.30f;
                g.fill(new RoundRectangle2D.Float(inset-grow,y+1f-grow,cw+2*grow,ch+2*grow,arc+2*grow,arc+2*grow));
            } else {
                g.fillRoundRect(3-i/2, Math.round(y+2+i/2f), w-6+i, h-7,
                    Math.round(arc+i), Math.round(arc+i));
            }
        }
        Shape card = new RoundRectangle2D.Float(inset,y,cw,ch,arc,arc);
        Color top = dark ? new Color(55,67,75,209) : new Color(255,255,255,170);
        Color bottom = dark ? new Color(37,45,51,231) : new Color(239,244,244,180);
        // Keep the material completely unchanged during hover. The light is outside it.
        g.setPaint(new GradientPaint(0,y,top,w,h,bottom));
        g.fill(card);
        if (k > 0f && interactive) {
            // A single-colour spotlight: opacity fades continuously with cursor distance.
            float px=pointer==null?w*.24f:Math.max(0,Math.min(w,pointer.x));
            float py=pointer==null?y:Math.max(0,Math.min(h,pointer.y));
            var center=new java.awt.geom.Point2D.Float(px,py);
            float radius=Math.max(42f,Math.min(112f,Math.max(w*.52f,h*.9f)));
            float strength=(dark?172f:188f)*k;
            float[] stops={0f,.12f,.24f,.36f,.48f,.60f,.72f,.84f,1f};
            Color[] colors=new Color[stops.length];
            for(int i=0;i<stops.length;i++){
                // Smooth raised-cosine fade; no abrupt colour or opacity boundary.
                double a=.5+.5*Math.cos(Math.PI*stops[i]);
                colors[i]=new Color(23,159,150,Math.round((float)(strength*a)));
            }
            float d=1.85f;
            Area ring=new Area(new RoundRectangle2D.Float(inset-d,y-d,cw+2*d,ch+2*d,arc+2*d,arc+2*d));
            ring.subtract(new Area(card));
            g.setPaint(new RadialGradientPaint(center,radius,stops,colors));
            g.fill(ring);
        }
        // Same faint white glass rim on both card and button; never a black outline.
        if (showRim) {
            g.setColor(dark ? new Color(205,229,238,32) : new Color(255,255,255,226));
            g.setStroke(new BasicStroke(1.1f));
            g.draw(card);
        }
    }

    static JPanel hoverPanel(boolean dark, LayoutManager layout, int top, int left, int bottom, int right) {
        return hoverPanel(dark,layout,top,left,bottom,right,1f);
    }

    static JPanel hoverPanel(boolean dark, LayoutManager layout, int top, int left, int bottom, int right, float strength) {
        class SoftCard extends JPanel {
            private float glow = 0f, target = 0f;
            private Point pointer;
            private long lastTick;
            private final Timer timer = new Timer(HOVER_FRAME_MS, e -> {
                long now=System.nanoTime();
                glow=hoverStep(glow,target,now-lastTick);lastTick=now;
                if (Math.abs(target-glow)<.012f) {glow=target;((Timer)e.getSource()).stop();}
                repaint();
            });
            private final MouseAdapter listener = new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { pointer=SwingUtilities.convertPoint(e.getComponent(),e.getPoint(),SoftCard.this); target(1f); }
                @Override public void mouseMoved(MouseEvent e) { pointer=SwingUtilities.convertPoint(e.getComponent(),e.getPoint(),SoftCard.this); if(target!=1f)target(1f); repaint(); }
                @Override public void mouseExited(MouseEvent e) {
                    Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), SoftCard.this);
                    if (!contains(p)) target(0f);
                }
            };
            private final ContainerAdapter descendants = new ContainerAdapter() {
                @Override public void componentAdded(ContainerEvent e) { watch(e.getChild()); }
                @Override public void componentRemoved(ContainerEvent e) { unwatch(e.getChild()); }
            };
            private void watch(Component c) {
                c.addMouseListener(listener); c.addMouseMotionListener(listener);
                if(c instanceof Container container) {
                    container.addContainerListener(descendants);
                    for(Component child:container.getComponents())watch(child);
                }
            }
            private void unwatch(Component c) {
                c.removeMouseListener(listener); c.removeMouseMotionListener(listener);
                if(c instanceof Container container) {
                    container.removeContainerListener(descendants);
                    for(Component child:container.getComponents())unwatch(child);
                }
            }
            SoftCard() {
                super(layout);setOpaque(false);
                setBorder(new EmptyBorder(top,left,bottom+4,right));
                watch(this);
            }
            private void target(float value) { target=value; if(!timer.isRunning()){lastTick=System.nanoTime();timer.start();} }
            @Override public void removeNotify(){timer.stop();target=glow=0;super.removeNotify();}
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g=(Graphics2D)graphics.create();quality(g);
                paintNotificationMaterial(g,getWidth(),getHeight(),dark,glow*Math.max(0f,Math.min(1f,strength)),false,true,pointer);g.dispose();
            }
        }
        return new SoftCard();
    }

    static void styleCombo(JComboBox<?> combo, boolean dark) {
        Color surface=dark?new Color(49,62,70):new Color(238,246,248);
        Color focusSurface=dark?new Color(62,80,91):new Color(220,238,245);
        combo.setBackground(surface);
        combo.setForeground(ink(dark));
        combo.setOpaque(false);
        combo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        combo.putClientProperty("JComponent.roundRect",true);
        combo.putClientProperty("FlatLaf.style", java.util.Map.ofEntries(
                java.util.Map.entry("arc",22),
                java.util.Map.entry("minimumWidth",0),
                java.util.Map.entry("borderWidth",0f),
                java.util.Map.entry("focusWidth",0),
                java.util.Map.entry("innerFocusWidth",0f),
                java.util.Map.entry("buttonStyle","none"),
                java.util.Map.entry("buttonSeparatorWidth",0f),
                java.util.Map.entry("buttonBackground",surface),
                java.util.Map.entry("buttonFocusedBackground",focusSurface),
                java.util.Map.entry("focusedBackground",focusSurface),
                java.util.Map.entry("buttonArrowColor",muted(dark)),
                java.util.Map.entry("buttonHoverArrowColor",focus(dark)),
                java.util.Map.entry("buttonPressedArrowColor",ink(dark)),
                java.util.Map.entry("popupBackground",GlassTheme.surface(dark)),
                java.util.Map.entry("selectionArc",12),
                java.util.Map.entry("selectionInsets",new Insets(2,3,2,3))
        ));
    }

    // One identical surface for the search field and payment filter selector.
    private static void paintSearchSurface(Graphics2D g,int w,int h,boolean dark,boolean focused) {
        if(w<=8||h<=8)return;
        Color top=focused?(dark?new Color(64,82,92):new Color(242,250,253))
                :(dark?new Color(47,58,65):new Color(249,253,253));
        Color bottom=focused?(dark?new Color(48,65,75):new Color(222,239,246))
                :(dark?new Color(34,45,52):new Color(230,239,241));
        Shape shape=new RoundRectangle2D.Float(1,1,w-3,h-4,Math.min(24,h-4),Math.min(24,h-4));
        g.setColor(new Color(24,38,46,dark?45:15));
        g.fillRoundRect(2,3,w-4,h-3,Math.min(24,h-3),Math.min(24,h-3));
        g.setPaint(new GradientPaint(0,0,top,0,h,bottom));g.fill(shape);
    }

    static <T> JComboBox<T> filterCombo(T[] values,boolean dark) {
        JComboBox<T> combo=new JComboBox<T>(values){
            @Override protected void paintComponent(Graphics graphics){
                Graphics2D g=(Graphics2D)graphics.create();quality(g);
                paintSearchSurface(g,getWidth(),getHeight(),dark,hasFocus()||isPopupVisible());
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        styleCombo(combo,dark);
        Color clear=new Color(0,0,0,0);
        combo.setBackground(clear);
        // Let the shared painted surface be visible behind the native dropdown.
        java.util.Map<String,Object> style=new java.util.HashMap<>();
        Object existing=combo.getClientProperty("FlatLaf.style");
        if(existing instanceof java.util.Map<?,?> map)
            map.forEach((k,v)->style.put(String.valueOf(k),v));
        style.put("buttonBackground",clear);
        style.put("buttonFocusedBackground",clear);
        style.put("focusedBackground",clear);
        style.put("arc",24);
        combo.putClientProperty("FlatLaf.style",style);
        combo.putClientProperty("JComponent.roundRect",false);
        combo.setOpaque(false);
        combo.addFocusListener(new FocusAdapter(){
            @Override public void focusGained(FocusEvent e){combo.repaint();}
            @Override public void focusLost(FocusEvent e){combo.repaint();}
        });
        return combo;
    }

    static JTextField searchField(boolean dark, String placeholder) {
        JTextField field = new JTextField() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g=(Graphics2D) graphics.create(); quality(g);
                int w=getWidth(),h=getHeight();
                paintSearchSurface(g,w,h,dark,hasFocus());
                g.dispose();
                super.paintComponent(graphics);
                Graphics2D iconGraphics=(Graphics2D)graphics.create();quality(iconGraphics);
                iconGraphics.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                iconGraphics.setColor(hasFocus()?focus(dark):muted(dark));
                int y=(getHeight()-12)/2;
                iconGraphics.drawOval(11,y,9,9);iconGraphics.drawLine(18,y+8,22,y+12);
                iconGraphics.dispose();
            }
        };
        field.setOpaque(false);
        field.setBorder(new EmptyBorder(5,30,5,10));
        field.setFont(new Font("SansSerif",Font.PLAIN,12));
        field.setForeground(ink(dark));
        field.setCaretColor(ink(dark));
        field.setSelectionColor(dark?new Color(64,87,106):new Color(197,220,238));
        field.setSelectedTextColor(ink(dark));
        field.putClientProperty("JTextField.placeholderText",placeholder);
        field.addFocusListener(new FocusAdapter(){
            @Override public void focusGained(FocusEvent e){field.repaint();}
            @Override public void focusLost(FocusEvent e){field.repaint();}
        });
        return field;
    }

    static JLabel noticeStrip(boolean dark, String message) {
        class Notice extends JLabel {
            private boolean initialized, urgent, warning;
            Notice() {
                super();
                initialized=true;
                setOpaque(false);
                setBorder(new EmptyBorder(5,19,5,8));
                setFont(new Font("SansSerif",Font.PLAIN,12));
                setPreferredSize(new Dimension(310,29));
                setMinimumSize(new Dimension(60,29));
                setText(message);
            }
            @Override public void setText(String text) {
                String value=text==null?"":text.trim();
                super.setText(value.replace("⚠️ ", "").replace("⏰ ", "").replace("⚡ ", ""));
                if(!initialized) return;
                String upper=value.toUpperCase(java.util.Locale.ROOT);
                urgent=upper.contains("URGENT") || upper.contains("TODAY!");
                warning=urgent || upper.contains("UPCOMING") || upper.contains("ACTIVE DUES");
                setForeground(ink(dark));
                setToolTipText(value);
                repaint();
            }
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g=(Graphics2D)graphics.create();quality(g);
                int w=getWidth(), h=getHeight();
                if(w>8&&h>8) {
                    g.setColor(urgent?(dark?new Color(248,135,140):new Color(190,58,65))
                            :warning?(dark?new Color(226,191,120):new Color(190,145,61))
                            :(dark?new Color(145,204,182):new Color(77,146,123)));
                    g.fillOval(7,(h-7)/2,7,7);
                }
                g.dispose();super.paintComponent(graphics);
            }
        }
        return new Notice();
    }

    static JButton button(String title, boolean dark, String variant, boolean nav, Icon icon) {
        return new GlassButton(title,dark,variant,nav,icon);
    }

    static JPanel brand(boolean dark, String workspace) {
        JPanel p = new JPanel(new BorderLayout(10,0)); p.setOpaque(false);
        JLabel logo = new JLabel(icon("brand",focus(dark),32));
        logo.setPreferredSize(new Dimension(36,36));
        JPanel words=new JPanel(); words.setOpaque(false); words.setLayout(new BoxLayout(words,BoxLayout.Y_AXIS));
        JLabel name=new JLabel("ClientHub"); name.setFont(new Font("SansSerif",Font.BOLD,20)); name.setForeground(ink(dark));
        JLabel role=new JLabel(workspace); role.setFont(new Font("SansSerif",Font.PLAIN,11)); role.setForeground(muted(dark));
        words.add(name); words.add(Box.createVerticalStrut(2)); words.add(role);
        p.add(logo,BorderLayout.WEST); p.add(words,BorderLayout.CENTER);
        p.setBorder(new EmptyBorder(4,8,10,4));
        return p;
    }

    static JLabel section(String title, boolean dark) {
        JLabel l=new JLabel(title); l.setFont(new Font("SansSerif",Font.BOLD,10));l.setForeground(muted(dark));
        l.setBorder(new EmptyBorder(0,12,6,0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    static Icon icon(String name, Color color, int size) {
        return new Icon() {
            public int getIconWidth(){return size;}
            public int getIconHeight(){return size;}
            public void paintIcon(Component c,Graphics graphics,int x,int y) {
                Graphics2D g=(Graphics2D)graphics.create();
                quality(g);g.translate(x,y);g.scale(size/24.0,size/24.0);
                g.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(color);
                switch(name) {
                    case "brand" -> {g.drawOval(3,3,13,17);g.drawOval(8,3,13,17);}
                    case "directory" -> {g.drawRoundRect(3,5,18,15,4,4);g.drawOval(6,8,5,5);g.drawLine(5,17,12,17);g.drawLine(14,10,18,10);g.drawLine(14,14,18,14);}
                    case "requests" -> {g.drawRoundRect(4,3,16,18,4,4);g.drawLine(8,8,16,8);g.drawLine(8,12,16,12);g.drawLine(8,16,13,16);}
                    case "export" -> {g.drawLine(12,3,12,15);g.drawLine(7,10,12,15);g.drawLine(17,10,12,15);g.drawRoundRect(4,15,16,6,3,3);}
                    case "calendar" -> {g.drawRoundRect(3,5,18,16,4,4);g.drawLine(3,10,21,10);g.drawLine(7,3,7,7);g.drawLine(17,3,17,7);}
                    case "payment" -> {g.drawRoundRect(3,5,18,14,4,4);g.drawLine(3,10,21,10);g.drawLine(7,15,10,15);}
                    case "refresh" -> {g.drawArc(4,4,16,16,30,285);g.drawLine(20,5,20,11);g.drawLine(20,11,14,11);}
                    case "user" -> {g.drawOval(8,3,8,8);g.drawArc(4,12,16,10,0,180);g.drawLine(4,18,4,21);g.drawLine(20,18,20,21);}
                    case "logout" -> {g.drawRoundRect(3,4,11,16,4,4);g.drawLine(10,12,22,12);g.drawLine(18,8,22,12);g.drawLine(22,12,18,16);}
                    case "plus" -> {g.drawLine(12,5,12,19);g.drawLine(5,12,19,12);}
                    default -> {g.drawRoundRect(5,5,14,14,4,4);g.drawLine(9,9,15,9);g.drawLine(9,13,15,13);}
                }
                g.dispose();
            }
        };
    }

    static void table(JTable table, boolean dark, int[] widths, boolean fixedWidth) {
        table.setRowHeight(42);
        table.setFont(new Font("SansSerif",Font.PLAIN,12));
        table.setForeground(ink(dark)); table.setBackground(surface(dark));
        table.setGridColor(rule(dark)); table.setShowVerticalLines(false); table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0,1));table.setFillsViewportHeight(true);
        table.setSelectionBackground(dark ? new Color(62,85,97) : new Color(211,228,234));
        table.setSelectionForeground(ink(dark));
        JTableHeader header=table.getTableHeader();
        header.setFont(new Font("SansSerif",Font.BOLD,12)); header.setForeground(muted(dark));
        header.setBackground(dark ? new Color(42,52,59) : new Color(231,237,238));
        header.setPreferredSize(new Dimension(0,40));header.setReorderingAllowed(false);
        if(fixedWidth) {
            table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            table.putClientProperty("ClientHub.responsiveColumns", Boolean.TRUE);
        }
        for(int i=0;i<widths.length && i<table.getColumnCount();i++) {
            TableColumn col=table.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]); col.setMinWidth(Math.min(55,widths[i]));
        }
    }

    /** Paint the native Swing header directly at screen resolution. */
    private static final class RoundedTableHeader extends JTableHeader {
        RoundedTableHeader(TableColumnModel model) { super(model); }
        @Override public void paint(Graphics graphics) {
            int w=getWidth(),h=getHeight();if(w<=1||h<=1)return;
            Graphics2D g=(Graphics2D)graphics.create();
            g.setColor(getBackground());g.fillRect(0,0,w,h);
            Area cells=new Area();
            for(int i=0;i<getColumnModel().getColumnCount();i++){
                Rectangle r=getHeaderRect(i);
                float arc=Math.min(20,Math.min(r.width-2,r.height-2));
                if(arc>0)cells.add(new Area(new RoundRectangle2D.Float(
                        r.x+1,r.y+1,r.width-2,r.height-2,arc,arc)));
            }
            g.clip(cells);
            // No intermediate image or font modification; preserve desktop text antialiasing.
            super.paint(g);g.dispose();
        }
    }

    /** The main Authority and Client tables use a dedicated glass header, not FlatLaf's
        square pressed-cell background. Native Swing still handles sorting and column resizing. */
    private static final class GlassChipHeader extends JTableHeader {
        private final boolean dark;
        private int hovered=-1,pressed=-1;
        GlassChipHeader(TableColumnModel columns,boolean dark) {
            super(columns);this.dark=dark;
            setOpaque(false);setBorder(new EmptyBorder(0,0,0,0));
            MouseAdapter mouse=new MouseAdapter(){
                @Override public void mouseMoved(MouseEvent e){hovered=columnAtPoint(e.getPoint());repaint();}
                @Override public void mouseEntered(MouseEvent e){hovered=columnAtPoint(e.getPoint());repaint();}
                @Override public void mouseExited(MouseEvent e){hovered=-1;pressed=-1;repaint();}
                @Override public void mousePressed(MouseEvent e){pressed=columnAtPoint(e.getPoint());repaint();}
                @Override public void mouseReleased(MouseEvent e){pressed=-1;hovered=columnAtPoint(e.getPoint());repaint();}
            };
            addMouseListener(mouse);addMouseMotionListener(mouse);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            // Transparent header: the single rounded table surface is painted by the scroll pane.
            g.setFont(getFont());
            FontMetrics fm=g.getFontMetrics();
            int sorted=-1;SortOrder order=SortOrder.UNSORTED;
            if(getTable()!=null&&getTable().getRowSorter()!=null&&!getTable().getRowSorter().getSortKeys().isEmpty()){
                RowSorter.SortKey key=getTable().getRowSorter().getSortKeys().get(0);
                sorted=getTable().convertColumnIndexToView(key.getColumn());order=key.getSortOrder();
            }
            for(int i=0;i<getColumnModel().getColumnCount();i++){
                Rectangle r=getHeaderRect(i);
                if(r.width<3)continue;
                int x=r.x+2,y=r.y+3,w=r.width-4,h=r.height-6;
                if(w<1||h<1)continue;
                boolean active=i==pressed||i==hovered||i==sorted;
                Color top=dark?(active?new Color(78,103,117):new Color(58,71,79)):
                        (active?new Color(213,232,237):new Color(253,255,255));
                Color bottom=dark?(active?new Color(53,71,82):new Color(42,52,59)):
                        (active?new Color(190,216,225):new Color(227,236,238));
                RoundRectangle2D chip=new RoundRectangle2D.Float(x,y,w,h,Math.min(23,h),Math.min(23,h));
                g.setColor(dark?new Color(12,19,24,65):new Color(77,106,114,32));
                g.fill(new RoundRectangle2D.Float(x,y+2,w,h,Math.min(23,h),Math.min(23,h)));
                g.setPaint(new GradientPaint(x,y,top,x,y+h,bottom));g.fill(chip);
                if(!active){
                    g.setColor(dark?new Color(202,224,233,35):new Color(255,255,255,230));g.draw(chip);
                }
                String label=String.valueOf(getColumnModel().getColumn(i).getHeaderValue());
                int arrow=i==sorted&&order!=SortOrder.UNSORTED?10:0;
                int available=Math.max(0,w-10-arrow);
                if(fm.stringWidth(label)>available){
                    while(!label.isEmpty()&&fm.stringWidth(label+"…")>available)label=label.substring(0,label.length()-1);
                    if(!label.isEmpty())label+="…";
                }
                g.setColor(ink(dark));
                int tx=x+(w-fm.stringWidth(label)-arrow)/2;
                int ty=y+(h-fm.getHeight())/2+fm.getAscent();
                Shape before=g.getClip();g.clip(chip);
                g.drawString(label,tx,ty);
                if(arrow>0){
                    int ax=tx+fm.stringWidth(label)+4,ay=y+h/2;
                    int dy=order==SortOrder.ASCENDING?3:-3;
                    g.drawLine(ax,ay+dy,ax+3,ay-dy);g.drawLine(ax+3,ay-dy,ax+6,ay+dy);
                }
                g.setClip(before);
            }
            g.dispose();
        }
    }

    static JScrollPane premiumTableScroll(JTable table,boolean dark){
        table.putClientProperty("ClientHub.premiumTable",Boolean.TRUE);
        table.setBackground(background(dark));
        table.setOpaque(false);
        table.setFillsViewportHeight(false);
        table.setRowHeight(48);table.setIntercellSpacing(new Dimension(0,6));
        table.setShowHorizontalLines(false);table.setShowVerticalLines(false);
        JTableHeader previous=table.getTableHeader();
        GlassChipHeader header=new GlassChipHeader(table.getColumnModel(),dark);
        header.setFont(previous.getFont());header.setForeground(previous.getForeground());
        header.setBackground(background(dark));header.setPreferredSize(new Dimension(0,46));
        header.setReorderingAllowed(previous.getReorderingAllowed());
        header.setResizingAllowed(previous.getResizingAllowed());
        table.setTableHeader(header);
        JScrollPane scroll=roundedTableScroll(table,dark,36);
        scroll.getViewport().setBackground(background(dark));
        scroll.getViewport().setOpaque(false);
        if(scroll.getColumnHeader()!=null)scroll.getColumnHeader().setOpaque(false);
        scroll.setViewportBorder(null);
        scroll.setBorder(new EmptyBorder(10,10,10,10));
        return scroll;
    }

    static JScrollPane roundedTableScroll(JTable table, boolean dark) {
        return roundedTableScroll(table, dark, 36);
    }

    static JScrollPane roundedTableScroll(JTable table, boolean dark, int cornerArc) {
        if(cornerArc>20){
            table.putClientProperty("ClientHub.roundSelection", Boolean.TRUE);
            JTableHeader original=table.getTableHeader();
            if(!(original instanceof RoundedTableHeader)&&!(original instanceof GlassChipHeader)){
                // Preserve the exact original native renderer, font, colors, height and interaction.
                JTableHeader header=new RoundedTableHeader(table.getColumnModel());
                header.setDefaultRenderer(original.getDefaultRenderer());
                header.setFont(original.getFont());
                header.setForeground(original.getForeground());
                header.setBackground(original.getBackground());
                header.setPreferredSize(original.getPreferredSize());
                header.setReorderingAllowed(original.getReorderingAllowed());
                header.setResizingAllowed(original.getResizingAllowed());
                table.setTableHeader(header);
            }
        }
        JScrollPane scroll = new JScrollPane(table) {
            @Override public void paint(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                int w=getWidth(),h=getHeight();
                if(w<=1||h<=1){g.dispose();return;}
                float arc=Math.min(cornerArc,Math.min(w,h));
                Shape outline = new RoundRectangle2D.Float(0.5f,0.5f,w-1f,h-1f,arc,arc);
                // One continuous rounded background, same radius at all four corners.
                // Every inner background is transparent on the main glass tables.
                if(Boolean.TRUE.equals(table.getClientProperty("ClientHub.premiumTable"))){
                    Graphics2D surfaceGraphics=(Graphics2D)graphics.create();quality(surfaceGraphics);
                    surfaceGraphics.setColor(background(dark));surfaceGraphics.fill(outline);surfaceGraphics.dispose();
                }
                g.clip(outline);
                super.paint(g);
                g.dispose();
                Graphics2D edge = (Graphics2D) graphics.create(); quality(edge);
                edge.setColor(rule(dark)); edge.setStroke(new BasicStroke(1.15f)); edge.draw(outline);
                edge.dispose();
            }
        };
        scroll.setOpaque(false);
        scroll.setBorder(new EmptyBorder(1,1,1,1));
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.getViewport().setBackground(surface(dark));
        if (Boolean.TRUE.equals(table.getClientProperty("ClientHub.responsiveColumns"))) {
            Runnable resize = () -> {
                int available = scroll.getViewport().getExtentSize().width;
                if (available <= 0) return;
                int naturalWidth = 0;
                for (int i = 0; i < table.getColumnCount(); i++) {
                    naturalWidth += table.getColumnModel().getColumn(i).getPreferredWidth();
                }
                int mode = available >= naturalWidth
                        ? JTable.AUTO_RESIZE_ALL_COLUMNS : JTable.AUTO_RESIZE_OFF;
                if (table.getAutoResizeMode() != mode) {
                    table.setAutoResizeMode(mode);
                    if (mode == JTable.AUTO_RESIZE_OFF) {
                        for (int i = 0; i < table.getColumnCount(); i++) {
                            TableColumn column = table.getColumnModel().getColumn(i);
                            column.setWidth(column.getPreferredWidth());
                        }
                    }
                    table.revalidate();
                    scroll.revalidate();
                }
                if (mode == JTable.AUTO_RESIZE_ALL_COLUMNS) {
                    table.setSize(available, Math.max(table.getHeight(), table.getPreferredSize().height));
                    table.doLayout();
                }
                table.repaint();
                table.getTableHeader().repaint();
            };
            scroll.getViewport().addComponentListener(new ComponentAdapter() {
                @Override public void componentResized(ComponentEvent e) { resize.run(); }
            });
            SwingUtilities.invokeLater(resize);
        }
        return scroll;
    }

    static TableCellRenderer renderer(boolean dark, int statusColumn, int firstAmount, int lastAmount, int emphasis) {
        return new DefaultTableCellRenderer() {
            private boolean roundedStart,roundedEnd,badge;
            private Color rowBase,badgeColor,outside;
            @Override protected void paintComponent(Graphics graphics){
                if(badge){
                    Graphics2D g=(Graphics2D)graphics.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                    int w=getWidth(),h=getHeight();
                    g.setColor(rowBase);g.fillRect(0,0,w,h);
                    g.setColor(badgeColor);int inset=6, height=Math.max(0,h-12);
                    g.fillRoundRect(inset,6,Math.max(0,w-2*inset),height,height,height);
                    g.dispose();
                }else if(roundedStart||roundedEnd){
                    Graphics2D g=(Graphics2D)graphics.create();quality(g);
                    int w=getWidth(),h=getHeight(),arc=Math.min(16,h);
                    g.setColor(outside);g.fillRect(0,0,w,h);
                    g.setColor(getBackground());g.fillRoundRect(0,0,w,h,arc,arc);
                    if(!roundedStart)g.fillRect(0,0,arc,h);
                    if(!roundedEnd)g.fillRect(Math.max(0,w-arc),0,arc,h);
                    g.dispose();
                }
                super.paintComponent(graphics);
            }
            @Override public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int col) {
                super.getTableCellRendererComponent(table,value,selected,focus,row,col);
                String text=value==null?"":value.toString();
                boolean status=col==statusColumn;
                setBorder(new EmptyBorder(0,9,0,9));
                setHorizontalAlignment(status ? SwingConstants.CENTER :
                        col>=firstAmount && col<=lastAmount ? SwingConstants.RIGHT : SwingConstants.LEFT);
                setFont(table.getFont().deriveFont(status || col==emphasis ? Font.BOLD : Font.PLAIN));
                boolean premium=Boolean.TRUE.equals(table.getClientProperty("ClientHub.premiumTable"));
                Color base=premium?(dark?new Color(49,59,66):new Color(246,250,250)):
                        row%2==0?surface(dark):dark?new Color(47,56,62):new Color(235,241,241);
                rowBase=base;outside=premium?table.getBackground():base;
                boolean round=premium || (selected && Boolean.TRUE.equals(table.getClientProperty("ClientHub.roundSelection")));
                roundedStart=round && col==0;
                roundedEnd=round && col==table.getColumnCount()-1;
                badge=false;badgeColor=base;
                setOpaque(!roundedStart&&!roundedEnd);
                setBackground(selected?table.getSelectionBackground():base);
                setForeground(selected ? table.getSelectionForeground() : ink(dark));
                if(status && !selected) {
                    if(("Paid".equalsIgnoreCase(text) || text.contains("4. Final") || "Delivered".equalsIgnoreCase(text))) {setBackground(dark?new Color(37,66,58):new Color(222,239,229));setForeground(dark?new Color(163,227,190):new Color(40,103,70));}
                    else if("Partial".equalsIgnoreCase(text) || "Pending".equalsIgnoreCase(text)) {setBackground(dark?new Color(68,59,42):new Color(243,235,213));setForeground(dark?new Color(237,206,136):new Color(119,86,36));}
                    else if("Unpaid".equalsIgnoreCase(text)) {setBackground(dark?new Color(73,48,52):new Color(244,227,228));setForeground(dark?new Color(244,174,180):new Color(143,63,67));}
                    if(!base.equals(getBackground())){
                        badge=true;badgeColor=getBackground();setOpaque(false);
                    }
                }
                return this;
            }
        };
    }

    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    private static Color mix(Color a, Color b, float f) {
        f=Math.max(0f,Math.min(1f,f));return new Color(
                Math.round(a.getRed()+(b.getRed()-a.getRed())*f),
                Math.round(a.getGreen()+(b.getGreen()-a.getGreen())*f),
                Math.round(a.getBlue()+(b.getBlue()-a.getBlue())*f),
                Math.round(a.getAlpha()+(b.getAlpha()-a.getAlpha())*f));
    }

    static final class GlassButton extends JButton {
        private final boolean dark, nav;
        private String variant;
        private float hover=0f, target=0f;
        private Point pointer;
        private boolean keyboardFocus = true;
        private final Timer animation;
        private long lastTick;
        GlassButton(String title,boolean dark,String variant,boolean nav,Icon icon) {
            super(title,icon); this.dark=dark; this.nav=nav; this.variant=variant;
            setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);
            setRolloverEnabled(true);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter tracker = new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e){pointer=e.getPoint();repaint();}
                @Override public void mouseMoved(MouseEvent e){pointer=e.getPoint();repaint();}
                @Override public void mouseDragged(MouseEvent e){pointer=e.getPoint();repaint();}
                @Override public void mousePressed(MouseEvent e){keyboardFocus=false;pointer=e.getPoint();repaint();}
            };
            addMouseListener(tracker); addMouseMotionListener(tracker);
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { keyboardFocus=e.getCause()!=FocusEvent.Cause.MOUSE_EVENT; repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) { keyboardFocus=true; repaint(); }
            });
            setFont(new Font("SansSerif",variant.equals("primary")||nav?Font.BOLD:Font.PLAIN,12));
            setForeground(variant.equals("danger")?(dark?new Color(249,175,179):new Color(139,56,63)):ink(dark));
            setHorizontalAlignment(nav?SwingConstants.LEFT:SwingConstants.CENTER);
            setBorder(new EmptyBorder(8,nav?13:15,10,nav?10:15));setIconTextGap(9);
            if(nav){setPreferredSize(new Dimension(190,45));setMaximumSize(new Dimension(Integer.MAX_VALUE,45));setAlignmentX(Component.LEFT_ALIGNMENT);}
            animation = new Timer(HOVER_FRAME_MS,e -> {
                long now=System.nanoTime();
                hover=hoverStep(hover,target,now-lastTick);lastTick=now;
                if(Math.abs(target-hover)<0.012f){hover=target;((Timer)e.getSource()).stop();}
                repaint();
            });
            getModel().addChangeListener(e -> {
                float next = isEnabled() && getModel().isRollover() ? 1f:0f;
                if(next!=target){target=next;if(!animation.isRunning()){lastTick=System.nanoTime();animation.start();}}
                repaint();
            });
        }
        void setVariant(String value) {
            variant=value;
            setFont(new Font("SansSerif",variant.equals("primary")||nav?Font.BOLD:Font.PLAIN,12));
            repaint();
        }
        @Override public void removeNotify(){animation.stop();hover=target=0;super.removeNotify();}
        @Override protected void paintComponent(Graphics graphics) {
            int w=getWidth(), h=getHeight();
            if (w<8 || h<8) { super.paintComponent(graphics); return; }
            Graphics2D g=(Graphics2D)graphics.create();
            quality(g);
            float k=isEnabled()?hover:0f;
            boolean pressed=getModel().isPressed()&&getModel().isArmed();
            // Keyboard focus is indicated by a tint, not a separate border.
            if (hasFocus() && keyboardFocus) k=Math.max(k,.24f);
            paintNotificationMaterial(g,w,h,dark,k,pressed,false,pointer);
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
