package com.bookingmanager.bookingmanager.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Locale;
import java.util.Properties;

/** Personal presentation details; does not modify authentication or booking data. */
public final class AccountProfileDialog extends JDialog {
    public AccountProfileDialog(JFrame owner,String username,String role,boolean dark) {
        super(owner, "My Profile — "+role, true);
        setSize(760,610);setMinimumSize(new Dimension(650,560));setLocationRelativeTo(owner);
        ProfileStore store=new ProfileStore(username,role);
        setContentPane(buildContent(store,dark,this::dispose));
    }

    static JPanel buildContent(ProfileStore store,boolean dark,Runnable close) {
        Properties data=store.load();
        JPanel root=GlassTheme.backdrop(dark,new BorderLayout(14,14));
        root.setBorder(new EmptyBorder(20,20,20,20));
        JPanel top=GlassTheme.panel(dark,new BorderLayout(10,0),12,16,12,16);
        JPanel title=new JPanel(new GridLayout(2,1,0,4));title.setOpaque(false);
        title.add(label("My Profile",23,true,dark));
        title.add(label("Manage your personal profile",12,false,dark));
        top.add(title,BorderLayout.WEST);
        JButton cancel=GlassTheme.button("Close",dark,"secondary",false,null);cancel.addActionListener(e->close.run());
        JPanel closeWrap=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));closeWrap.setOpaque(false);cancel.setPreferredSize(new Dimension(86,36));closeWrap.add(cancel);top.add(closeWrap,BorderLayout.EAST);root.add(top,BorderLayout.NORTH);

        JPanel portraitPanel=GlassTheme.panel(dark,new BorderLayout(0,12),18,14,18,14);
        portraitPanel.setPreferredSize(new Dimension(220,0));
        JPanel portrait=new JPanel();portrait.setOpaque(false);portrait.setLayout(new BoxLayout(portrait,BoxLayout.Y_AXIS));
        Avatar avatar=new Avatar(dark,store.username,store.loadPhoto());
        avatar.setAlignmentX(Component.CENTER_ALIGNMENT);portrait.add(avatar);
        portrait.add(Box.createVerticalStrut(10));
        JLabel display=label(data.getProperty("name",store.username),16,true,dark);
        display.setAlignmentX(Component.CENTER_ALIGNMENT);portrait.add(display);
        JLabel roleLabel=label(store.role+" account",11,false,dark);roleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);portrait.add(roleLabel);
        portrait.add(Box.createVerticalStrut(18));
        JButton change=GlassTheme.button("Choose photo",dark,"primary",false,GlassTheme.icon("user",GlassTheme.ink(dark),16));
        change.setAlignmentX(Component.CENTER_ALIGNMENT);portrait.add(change);
        portrait.add(Box.createVerticalStrut(6));
        JButton remove=GlassTheme.button("Remove photo",dark,"secondary",false,null);remove.setAlignmentX(Component.CENTER_ALIGNMENT);portrait.add(remove);
        change.addActionListener(e->{
            JFileChooser chooser=new JFileChooser();chooser.setFileFilter(new FileNameExtensionFilter("Images (JPG, PNG)","jpg","jpeg","png"));
            if(chooser.showOpenDialog(root)==JFileChooser.APPROVE_OPTION){
                try{avatar.setPhoto(ProfileStore.readPhoto(chooser.getSelectedFile().toPath()));}
                catch(Exception ex){JOptionPane.showMessageDialog(root,"Could not open that photo. Use a JPG or PNG under 10 MB.","Profile photo",JOptionPane.WARNING_MESSAGE);}
            }
        });
        remove.addActionListener(e->avatar.setPhoto(null));
        portraitPanel.add(portrait,BorderLayout.NORTH);
        JLabel note=label("<html>Photo and contact details<br>stay on this device.</html>",11,false,dark);portraitPanel.add(note,BorderLayout.SOUTH);
        root.add(portraitPanel,BorderLayout.WEST);

        JPanel main=GlassTheme.panel(dark,new BorderLayout(0,14),18,18,16,18);
        JPanel fields=new JPanel();fields.setOpaque(false);fields.setLayout(new BoxLayout(fields,BoxLayout.Y_AXIS));
        JTextField name=field(data.getProperty("name",store.username),true);
        JTextField user=field(store.username,false);
        JTextField role=field(store.role,false);
        JTextField email=field(data.getProperty("email",""),true);
        JTextField phone=field(data.getProperty("phone",""),true);
        addField(fields,"Display name",name,dark);
        addField(fields,"Username",user,dark);
        addField(fields,"Account role",role,dark);
        addField(fields,"Email address",email,dark);
        addField(fields,"Phone number",phone,dark);
        main.add(fields,BorderLayout.NORTH);

        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));actions.setOpaque(false);
        if("Authority".equals(store.role)){
            JButton manage=GlassTheme.button("Manage Authority",dark,"secondary",false,null);
            manage.setPreferredSize(new Dimension(152,39));
            manage.addActionListener(e->AuthAndClientPortal.showAuthorityCreateDialog(root,store.username,dark));
            actions.add(manage);
        }
        JButton save=GlassTheme.button("Save profile",dark,"primary",false,null);save.setPreferredSize(new Dimension(132,39));
        actions.add(save);
        save.addActionListener(e->{
            String displayName=name.getText().trim(), mail=email.getText().trim(), tel=phone.getText().trim();
            if(displayName.isEmpty()){JOptionPane.showMessageDialog(root,"Enter your display name.","Missing name",JOptionPane.WARNING_MESSAGE);return;}
            if(!mail.isEmpty()&&(!mail.contains("@")||mail.startsWith("@")||mail.endsWith("@"))){JOptionPane.showMessageDialog(root,"Enter a valid email or leave it blank.","Invalid email",JOptionPane.WARNING_MESSAGE);return;}
            try {
                Properties p=new Properties();p.setProperty("name",displayName);p.setProperty("email",mail);p.setProperty("phone",tel);
                store.save(p,avatar.photo);display.setText(displayName);
                JOptionPane.showMessageDialog(root,"Your profile was saved on this device.","Profile saved",JOptionPane.INFORMATION_MESSAGE);
            } catch(IOException ex){JOptionPane.showMessageDialog(root,"Unable to save profile: "+ex.getMessage(),"Save failed",JOptionPane.ERROR_MESSAGE);}
        });
        main.add(actions,BorderLayout.SOUTH);root.add(main,BorderLayout.CENTER);return root;
    }
    private static JLabel label(String text,int size,boolean bold,boolean dark){
        JLabel l=new JLabel(text);l.setFont(new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,size));
        l.setForeground(bold?GlassTheme.ink(dark):GlassTheme.muted(dark));return l;
    }
    private static JTextField field(String value,boolean editable){
        JTextField text=new JTextField(value);text.setEditable(editable);
        text.setPreferredSize(new Dimension(320,35));text.setMaximumSize(new Dimension(Integer.MAX_VALUE,35));
        text.setAlignmentX(Component.LEFT_ALIGNMENT);return text;
    }
    private static void addField(JPanel form,String name,JTextField input,boolean dark){
        JLabel l=label(name,12,true,dark);l.setAlignmentX(Component.LEFT_ALIGNMENT);form.add(l);form.add(Box.createVerticalStrut(4));form.add(input);form.add(Box.createVerticalStrut(11));
    }
    private static final class Avatar extends JComponent {
        private final boolean dark;private final String username;private BufferedImage photo;
        Avatar(boolean dark,String name,BufferedImage photo){this.dark=dark;this.username=name;this.photo=photo;setPreferredSize(new Dimension(124,124));setMaximumSize(new Dimension(124,124));}
        void setPhoto(BufferedImage p){photo=p;repaint();}
        @Override protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();GlassTheme.quality(g);
            int d=Math.min(getWidth()-8,getHeight()-8);if(d<5){g.dispose();return;}int x=(getWidth()-d)/2,y=(getHeight()-d)/2;
            Shape circle=new Ellipse2D.Float(x,y,d,d);g.setClip(circle);
            if(photo!=null){int side=Math.min(photo.getWidth(),photo.getHeight()),sx=(photo.getWidth()-side)/2,sy=(photo.getHeight()-side)/2;g.drawImage(photo,x,y,x+d,y+d,sx,sy,sx+side,sy+side,null);}
            else {g.setPaint(new GradientPaint(x,y,dark?new Color(86,119,133):new Color(232,242,243),x+d,y+d,dark?new Color(41,65,77):new Color(180,211,219)));g.fill(circle);
                String initials=username.isBlank()?"?":username.substring(0,Math.min(2,username.length())).toUpperCase(Locale.ROOT);
                g.setColor(GlassTheme.ink(dark));g.setFont(new Font("SansSerif",Font.BOLD,30));FontMetrics fm=g.getFontMetrics();g.drawString(initials,(getWidth()-fm.stringWidth(initials))/2,(getHeight()+fm.getAscent()-fm.getDescent())/2);}
            g.setClip(null);g.setColor(dark?new Color(203,229,239,80):Color.WHITE);g.setStroke(new BasicStroke(2));g.draw(circle);g.dispose();
        }
    }
    static final class ProfileStore {
        final String username, role;
        private final Path dir;
        ProfileStore(String username,String role) {
            this.username=username==null||username.isBlank()?"User":username.trim();
            this.role="Authority".equals(role)?"Authority":"Client";
            String key=this.role+":"+this.username;
            try { key=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8))); }
            catch(Exception e){throw new IllegalStateException("Unable to identify account profile",e);}
            dir=Path.of(System.getProperty("user.home"),".clienthub","profiles",key);
        }
        Properties load(){Properties p=new Properties();Path f=dir.resolve("profile.properties");if(Files.isRegularFile(f))try(InputStream in=Files.newInputStream(f)){p.load(in);}catch(IOException ex){/* use account defaults */}return p;}
        BufferedImage loadPhoto(){Path f=dir.resolve("avatar.png");if(Files.isRegularFile(f))try{return readPhoto(f);}catch(Exception ex){return null;}return null;}
        void save(Properties p,BufferedImage photo) throws IOException {
            Files.createDirectories(dir);
            Path tmp=Files.createTempFile(dir,"profile-",".tmp");
            try{try(OutputStream out=Files.newOutputStream(tmp)){p.store(out,"ClientHub local profile");}move(tmp,dir.resolve("profile.properties"));}finally{Files.deleteIfExists(tmp);}
            if(photo==null){Files.deleteIfExists(dir.resolve("avatar.png"));return;}
            Path img=Files.createTempFile(dir,"photo-",".png");
            try{if(!ImageIO.write(photo,"png",img.toFile()))throw new IOException("Image encoder unavailable");move(img,dir.resolve("avatar.png"));}finally{Files.deleteIfExists(img);}
        }
        private static void move(Path src,Path dst)throws IOException{try{Files.move(src,dst,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(src,dst,StandardCopyOption.REPLACE_EXISTING);}}
        static BufferedImage readPhoto(Path path)throws IOException{
            if(!Files.isRegularFile(path)||Files.size(path)>10L*1024*1024)throw new IOException("Photo too large or missing");
            try(ImageInputStream stream=ImageIO.createImageInputStream(path.toFile())){
                if(stream==null)throw new IOException("Unsupported image");
                Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())throw new IOException("Unsupported image");
                ImageReader r=readers.next();
                try{r.setInput(stream,true,true);int w=r.getWidth(0),h=r.getHeight(0);
                    if(w<1||h<1||w>12000||h>12000||(long)w*h>50_000_000L)throw new IOException("Unsupported image dimensions");
                    var param=r.getDefaultReadParam();int sample=Math.max(1,Math.min(w,h)/1024);param.setSourceSubsampling(sample,sample,0,0);
                    BufferedImage src=r.read(0,param);if(src==null)throw new IOException("Invalid image");
                    int side=Math.min(src.getWidth(),src.getHeight()),sx=(src.getWidth()-side)/2,sy=(src.getHeight()-side)/2;
                    BufferedImage out=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB);Graphics2D g=out.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(src,0,0,512,512,sx,sy,sx+side,sy+side,null);g.dispose();return out;
                }finally{r.dispose();}
            }
        }
    }
}
