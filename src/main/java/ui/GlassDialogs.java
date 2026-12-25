package com.bookingmanager.bookingmanager.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Consistent rounded glass dialogs. Caller owns validation, persistence, and business rules. */
final class GlassDialogs {
    private GlassDialogs(){}

    static boolean confirm(Component parent,String title,boolean dark,Object... fields) {
        return choose(parent,title,dark,fields,new String[]{"OK","Cancel"},0)==0;
    }

    static boolean confirm(Component parent,String title,boolean dark,String positiveLabel,Object[] fields) {
        return choose(parent,title,dark,fields,new String[]{positiveLabel,"Cancel"},0)==0;
    }

    static String input(Component parent,String title,boolean dark,Object message,String initial) {
        JTextField field=new JTextField(initial==null?"":initial,18);
        return confirm(parent,title,dark,message,field)?field.getText():null;
    }

    static void message(Component parent,String title,boolean dark,Object message,boolean error) {
        choose(parent,title,dark,new Object[]{message},new String[]{"Close"},0,error);
    }

    static int choose(Component parent,String title,boolean dark,String message,String... options) {
        return choose(parent,title,dark,new Object[]{message},options,0);
    }

    static int choose(Component parent,String title,boolean dark,Object[] fields,String[] options,int defaultOption) {
        return choose(parent,title,dark,fields,options,defaultOption,false);
    }

    private static int choose(Component parent,String title,boolean dark,Object[] fields,String[] options,int defaultOption,boolean error) {
        Window owner=parent instanceof Window w?w:parent==null?null:SwingUtilities.getWindowAncestor(parent);
        JDialog dialog=new JDialog(owner,title,Dialog.ModalityType.APPLICATION_MODAL);
        AtomicInteger result=new AtomicInteger(-1);
        JButton[] buttons=new JButton[options.length];
        for(int i=0;i<options.length;i++){
            final int selected=i;
            String variant=i==0?(error?"danger":"primary"):"secondary";
            buttons[i]=GlassTheme.button(options[i],dark,variant,false,null);
            Dimension preferred=buttons[i].getPreferredSize();
            buttons[i].setPreferredSize(new Dimension(Math.max(88,preferred.width),38));
            buttons[i].addActionListener(e->{result.set(selected);dialog.dispose();});
        }
        JPanel root=buildContent(title,dark,fields,buttons,error);
        dialog.setContentPane(root);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        if(defaultOption>=0 && defaultOption<buttons.length)dialog.getRootPane().setDefaultButton(buttons[defaultOption]);
        dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        Dimension wanted=dialog.getSize();
        Rectangle screen=owner!=null&&owner.getGraphicsConfiguration()!=null
                ? owner.getGraphicsConfiguration().getBounds()
                : GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width=Math.min(Math.max(430,wanted.width),Math.max(260,screen.width-60));
        int height=Math.min(Math.max(158,wanted.height),Math.max(140,screen.height-90));
        dialog.setSize(width,height);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
        return result.get();
    }

    /** Exposed for the custom form previews; works without constructing a native window. */
    static JPanel buildContent(String title,boolean dark,Object[] fields,JButton[] buttons,boolean error) {
        JPanel root=content(dark,new BorderLayout(0,10),16,16,16,16);
        JPanel card=GlassTheme.panel(dark,new BorderLayout(0,10),15,18,12,18);
        JLabel heading=new JLabel(title);
        heading.setFont(new Font("SansSerif",Font.BOLD,17));
        heading.setForeground(error?(dark?new Color(255,190,190):new Color(152,44,55)):GlassTheme.ink(dark));
        card.add(heading,BorderLayout.NORTH);
        JPanel body=new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body,BoxLayout.Y_AXIS));
        for(Object field:fields)addField(body,field,dark);
        JScrollPane scroll=new JScrollPane(body,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        Dimension bodySize=body.getPreferredSize();
        scroll.setPreferredSize(new Dimension(Math.max(360,bodySize.width+20),Math.min(598,Math.max(35,bodySize.height+2))));
        card.add(scroll,BorderLayout.CENTER);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,7,1));
        actions.setOpaque(false);
        for(JButton button:buttons)actions.add(button);
        card.add(actions,BorderLayout.SOUTH);
        root.add(card,BorderLayout.CENTER);
        return root;
    }

    static JPanel content(boolean dark,LayoutManager layout,int top,int left,int bottom,int right) {
        JPanel root=GlassTheme.backdrop(dark,layout);
        root.setBorder(new EmptyBorder(top,left,bottom,right));
        return root;
    }

    private static void addField(JPanel body,Object field,boolean dark) {
        if(field==null)return;
        if(field instanceof Object[] array) {for(Object item:array)addField(body,item,dark);return;}
        Component c;
        if(field instanceof Component supplied) {
            c=supplied;
            style(c,dark);
        } else {
            String str=String.valueOf(field);
            JLabel label=new JLabel(str);
            label.setFont(new Font("SansSerif",Font.PLAIN,12));
            label.setForeground(GlassTheme.ink(dark));
            if(str.indexOf('\n')>=0 || str.length()>64) {
                label.setText("<html><div style='width: 340px'>"+escape(str).replace("\n","<br>")+"</div></html>");
            }
            c=label;
        }
        if(c instanceof JComponent j) {
            j.setAlignmentX(Component.LEFT_ALIGNMENT);
            // Preserve the supplied font and let input rows stretch to the full dialog width.
            Dimension pref=j.getPreferredSize();
            if(j instanceof JTextField||j instanceof JComboBox<?>||j instanceof BookingDatePicker)
                j.setMaximumSize(new Dimension(Integer.MAX_VALUE,Math.max(pref.height,34)));
            else if(j instanceof JLabel)
                j.setMaximumSize(new Dimension(Integer.MAX_VALUE,pref.height));
        }
        body.add(c);
        body.add(Box.createVerticalStrut(c instanceof JLabel?5:8));
    }

    private static String escape(String value) {
        return value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
    }

    private static void style(Component c,boolean dark) {
        if(c instanceof JComboBox<?> combo) {
            GlassTheme.styleCombo(combo,dark);
            Dimension p=combo.getPreferredSize();
            combo.setPreferredSize(new Dimension(Math.max(p.width,190),Math.max(30,p.height)));
        } else if(c instanceof JTextComponent edit) {
            edit.setBackground(GlassTheme.surface(dark));
            edit.setForeground(GlassTheme.ink(dark));
            edit.setCaretColor(GlassTheme.ink(dark));
            if(edit instanceof JTextField) {
                edit.putClientProperty("JComponent.roundRect",true);
                edit.putClientProperty("FlatLaf.style","arc: 18; focusWidth: 0; innerFocusWidth: 0");
                Dimension p=edit.getPreferredSize();
                edit.setPreferredSize(new Dimension(Math.max(p.width,190),Math.max(32,p.height)));
            }
        } else if(c instanceof JLabel label) {
            label.setForeground(GlassTheme.ink(dark));
        } else if(c instanceof JPanel panel) {
            panel.setOpaque(false);
            for(Component child:panel.getComponents())style(child,dark);
        }
    }
}
