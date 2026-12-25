package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.customException.*;
import com.bookingmanager.bookingmanager.database.BookingDAO;
import com.formdev.flatlaf.*;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.geom.*;
import java.sql.SQLException;

public class AuthAndClientPortal extends JFrame {
    private final BookingDAO bookingDAO = new BookingDAO();
    private boolean darkMode = false, isAuthorityMode = true, passwordVisible = false;

    private JButton btnAuthority, btnClient;
    private JLabel lblSubtitle, lblUserLabel, lblHint;
    private JTextField txtUser;
    private JPasswordField txtPass;

    public AuthAndClientPortal() {
        setTitle("ClientHub — Login");
        setSize(1280, 760);
        setMinimumSize(new Dimension(1080, 640));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        applyTheme();
        initUI();
    }

    public static void showLoginWindow() {
        new AuthAndClientPortal().setVisible(true);
    }

    private void applyTheme() {
        try {
            UIManager.setLookAndFeel(darkMode ? new FlatDarkLaf() : new FlatLightLaf());
            GlassTheme.install(darkMode);
        } catch (Exception ignored) {
        }
    }

    private Color rightBg() { return GlassTheme.background(darkMode); }
    private Color textMain() { return GlassTheme.ink(darkMode); }
    private Color textMuted() { return GlassTheme.muted(darkMode); }
    private Color accent() { return GlassTheme.focus(darkMode); }

    private void initUI() {
        JPanel root = GlassTheme.backdrop(darkMode, new GridLayout(1, 2, 16, 0));
        root.setBorder(new EmptyBorder(22, 22, 22, 22));

        JPanel hero = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                paintHero((Graphics2D) g.create(), getWidth(), getHeight());
            }
        };
        hero.setOpaque(false);
        hero.setBorder(new EmptyBorder(32, 36, 28, 36));

        JPanel brandBox = new JPanel();
        brandBox.setLayout(new BoxLayout(brandBox, BoxLayout.Y_AXIS));
        brandBox.setOpaque(false);

        JLabel lblBrand = label("ClientHub", 22, Font.BOLD, textMain());
        lblBrand.setIcon(GlassTheme.icon("brand", accent(), 30));
        lblBrand.setIconTextGap(10);
        JLabel lblTag = label("BOOKING & CLIENT MANAGEMENT", 11, Font.BOLD, textMuted());
        JLabel lblTitle = label("<html>Simplify your<br>booking &amp; client<br>workspace.</html>", 33, Font.BOLD, textMain());
        lblTitle.setBorder(new EmptyBorder(20, 0, 0, 0));

        brandBox.add(lblBrand);
        brandBox.add(lblTag);
        brandBox.add(lblTitle);
        hero.add(brandBox, BorderLayout.NORTH);
        JLabel caption = label("Bookings, payments and clients in one place.", 12, Font.PLAIN, textMuted());
        hero.add(caption, BorderLayout.SOUTH);

        root.add(hero);
        root.add(buildRightPanel());
        setContentPane(root);
    }

    private void paintHero(Graphics2D g2, int w, int h) {
        GlassTheme.quality(g2);
        if(w<10 || h<10){g2.dispose();return;}
        Shape base = new RoundRectangle2D.Float(1,1,w-2,h-6,30,30);
        g2.setPaint(new GradientPaint(0,0,darkMode ? new Color(68,84,95) : new Color(252,255,254),
                w,h,darkMode ? new Color(37,48,55) : new Color(207,222,226)));
        g2.fill(base);g2.setColor(darkMode ? new Color(213,233,240,55) : new Color(255,255,255,235));g2.draw(base);
        Shape old=g2.getClip();g2.clip(base);
        float cx=w*.60f, cy=h*.60f;
        g2.setColor(darkMode?new Color(135,177,196,30):new Color(255,255,255,112));
        g2.fill(new Ellipse2D.Float(cx-w*.33f,cy-w*.30f,w*.66f,w*.66f));
        g2.setColor(darkMode?new Color(126,173,194,35):new Color(181,210,218,80));
        g2.fill(new Ellipse2D.Float(cx-w*.05f,cy-w*.17f,w*.50f,w*.50f));
        int cardW = Math.min(322,w-85), cardH = 145, x = (w-cardW)/2, y=Math.max(205,(int)(h*.50f));
        Shape card=new RoundRectangle2D.Float(x,y,cardW,cardH,25,25);
        g2.setColor(new Color(20,40,50,darkMode?35:14));g2.fill(new RoundRectangle2D.Float(x,y+6,cardW,cardH,25,25));
        g2.setPaint(new GradientPaint(x,y,darkMode?new Color(79,100,112,219):new Color(255,255,255,220),x+cardW,y+cardH,darkMode?new Color(46,61,69,220):new Color(232,241,241,211)));
        g2.fill(card);g2.setColor(darkMode?new Color(239,250,255,70):new Color(255,255,255,240));g2.draw(card);
        g2.setColor(textMain());g2.setFont(new Font("SansSerif",Font.BOLD,17));g2.drawString("Client workspace",x+20,y+30);
        g2.setColor(textMuted());g2.setFont(new Font("SansSerif",Font.PLAIN,12));g2.drawString("Bookings",x+20,y+61);g2.drawString("Payments",x+20,y+91);g2.drawString("Invoices",x+20,y+121);
        for(int row=0;row<3;row++){int yy=y+48+row*30;g2.setColor(darkMode?new Color(141,175,188,86):new Color(179,202,209,120));g2.fillRoundRect(x+cardW-112,yy,86,14,14,14);}
        g2.setClip(old);g2.dispose();
    }

    // Both login controls keep their original shape and receive a static turquoise focus ring.
    static JTextField loginField(boolean password,boolean dark){
        JTextField field=password?new JPasswordField(){
            @Override protected void paintBorder(Graphics graphics){if(hasFocus())paintLoginFocusRing(graphics,getWidth(),getHeight());else super.paintBorder(graphics);}
        }:new JTextField(){
            @Override protected void paintBorder(Graphics graphics){if(hasFocus())paintLoginFocusRing(graphics,getWidth(),getHeight());else super.paintBorder(graphics);}
        };
        field.putClientProperty("FlatLaf.style",dark
                ?"focusWidth: 0; innerFocusWidth: 0; focusedBorderColor: #179F96; borderColor: #46555D"
                :"focusWidth: 0; innerFocusWidth: 0; focusedBorderColor: #179F96; borderColor: #CDD8DB");
        field.addFocusListener(new java.awt.event.FocusAdapter(){
            public void focusGained(java.awt.event.FocusEvent e){field.repaint();}
            public void focusLost(java.awt.event.FocusEvent e){field.repaint();}
        });
        return field;
    }
    static void paintLoginFocusRing(Graphics graphics,int width,int height){
        if(width<4||height<4)return;
        Graphics2D g=(Graphics2D)graphics.create();GlassTheme.quality(g);
        float arc=Math.min(22,height-2f);
        g.setColor(new Color(23,159,150));g.setStroke(new BasicStroke(1.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.draw(new RoundRectangle2D.Float(1,1,width-2f,height-2f,arc,arc));g.dispose();
    }

    private JPanel buildRightPanel() {
        JPanel right = GlassTheme.panel(darkMode, new BorderLayout(), 24, 28, 20, 28);

        JButton btnTheme = button(darkMode ? "Light Mode" : "Dark Mode", 112, 34, null, null);
        btnTheme.addActionListener(e -> {
            darkMode = !darkMode;
            applyTheme();
            initUI();
            revalidate();
            repaint();
        });
        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        topBar.setOpaque(false);
        topBar.add(btnTheme);
        right.add(topBar, BorderLayout.NORTH);

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setOpaque(false);
        form.setPreferredSize(new Dimension(420, 420));

        lblSubtitle = label("", 12, Font.PLAIN, textMuted());
        lblUserLabel = label("", 12, Font.BOLD, textMain());
        lblHint = label("", 11, Font.PLAIN, textMuted());

        btnAuthority = button("Authority", 190, 36, null, null);
        btnClient = button("Client Portal", 190, 36, null, null);
        btnAuthority.addActionListener(e -> switchRole(true));
        btnClient.addActionListener(e -> switchRole(false));

        JPanel roleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        roleRow.setOpaque(false);
        roleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        roleRow.setMaximumSize(new Dimension(420, 38));
        roleRow.add(btnAuthority);
        roleRow.add(btnClient);

        txtUser = loginField(false,darkMode);
        txtUser.setPreferredSize(new Dimension(420, 40));
        txtUser.setMaximumSize(new Dimension(420, 40));
        txtUser.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtPass = (JPasswordField)loginField(true,darkMode);
        txtPass.putClientProperty("JTextField.placeholderText", "Enter password");
        txtPass.addActionListener(e -> handleLogin());

        JButton btnShow = button("Show", 72, 40, null, null);
        btnShow.addActionListener(e -> {
            passwordVisible = !passwordVisible;
            txtPass.setEchoChar(passwordVisible ? (char) 0 : '•');
            btnShow.setText(passwordVisible ? "Hide" : "Show");
        });

        JPanel passRow = new JPanel(new BorderLayout(8, 0));
        passRow.setOpaque(false);
        passRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        passRow.setPreferredSize(new Dimension(420, 40));
        passRow.setMaximumSize(new Dimension(420, 40));
        passRow.add(txtPass, BorderLayout.CENTER);
        passRow.add(btnShow, BorderLayout.EAST);

        JButton btnLogin = button("Login", 160, 40, accent(), Color.WHITE);
        btnLogin.addActionListener(e -> handleLogin());

        JButton btnRegister = button("Create Account", 150, 40, null, null);
        btnRegister.addActionListener(e -> openCreateAccountDialog());

        JButton btnForgot = button("Forgot Password?", 132, 40, null, null);
        btnForgot.addActionListener(e -> openForgotPasswordDialog());

        JPanel actionRow = new JPanel(new GridLayout(1, 3, 7, 0));
        actionRow.setOpaque(false);
        actionRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        actionRow.setPreferredSize(new Dimension(420, 40));
        actionRow.setMaximumSize(new Dimension(420, 40));
        actionRow.setMinimumSize(new Dimension(414, 40));
        actionRow.add(btnLogin);
        actionRow.add(btnRegister);
        actionRow.add(btnForgot);

        form.add(label("Welcome back", 27, Font.BOLD, textMain()));
        form.add(Box.createVerticalStrut(4));
        form.add(lblSubtitle);
        form.add(Box.createVerticalStrut(18));
        form.add(roleRow);
        form.add(Box.createVerticalStrut(18));
        form.add(lblUserLabel);
        form.add(Box.createVerticalStrut(6));
        form.add(txtUser);
        form.add(Box.createVerticalStrut(14));
        form.add(label("Password", 12, Font.BOLD, textMain()));
        form.add(Box.createVerticalStrut(6));
        form.add(passRow);
        form.add(Box.createVerticalStrut(8));
        form.add(lblHint);
        form.add(Box.createVerticalStrut(20));
        form.add(actionRow);


        switchRole(isAuthorityMode);

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);
        centerWrap.add(form);
        right.add(centerWrap, BorderLayout.CENTER);
        right.add(label("ClientHub Workspace  ·  Desktop application", 11, Font.PLAIN, textMuted()), BorderLayout.SOUTH);
        return right;
    }

    private void switchRole(boolean auth) {
        isAuthorityMode = auth;
        txtUser.setText(auth ? "admin" : "");
        txtPass.setText("");

        ((GlassTheme.GlassButton)btnAuthority).setVariant(auth ? "primary" : "secondary");
        ((GlassTheme.GlassButton)btnClient).setVariant(auth ? "secondary" : "primary");

        lblSubtitle.setText(auth ? "Sign in to the authority dashboard" : "Sign in to view your bookings & invoices");
        lblUserLabel.setText(auth ? "Username" : "Client Username");
        txtUser.putClientProperty("JTextField.placeholderText", auth ? "Enter username" : "Enter your username");
        String authorityHint="Authority accounts are managed in the dashboard";
        if(auth)try{if(AccountSecurity.needsInitialAuthority())authorityHint="First run: choose Login to set your admin password.";}catch(SQLException ignored){}
        lblHint.setText(auth?authorityHint:"Starts with letter (no space) • Pass ≥8 chars (A-Z, a-z, 0-9 & special)");
    }

    private void openCreateAccountDialog() {
        JTextField tfUser = new JTextField(isAuthorityMode ? "" : txtUser.getText().trim());
        JPasswordField tfPass = new JPasswordField();
        JTextField tfPhone = new JTextField();

        Object[] fields = {
                "Create a Client account. Authority accounts must be created by an existing Authority.",
                "Username (letter first, no space):", tfUser,
                "Password (≥8, A-Z, a-z, 0-9, special):", tfPass,
                "Phone (optional):", tfPhone
        };
        if (!GlassDialogs.confirm(this, "Create Client Account", darkMode, "Create Account", fields)) return;

        String u = tfUser.getText().trim(), p = new String(tfPass.getPassword());
        String err = validateCredentials(u, p);
        if (!err.isEmpty()) {
            JOptionPane.showMessageDialog(this, err, "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (u.contains(":") || u.codePoints().anyMatch(Character::isWhitespace) || "admin".equalsIgnoreCase(u) || !AccountSecurity.validNewPassword(p)) {
            JOptionPane.showMessageDialog(this, "Reserved username or password has spaces at its ends.", "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            if (bookingDAO.isUsernameTaken(u)) {
                JOptionPane.showMessageDialog(this, "Username already exists!", "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (bookingDAO.registerClient(u, p, tfPhone.getText().trim())) {
                switchRole(false);
                txtUser.setText(u);
                txtPass.setText("");
                JOptionPane.showMessageDialog(this, "Client account created! You can log in now.", "Success", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Username already exists!", "Warning", JOptionPane.WARNING_MESSAGE);
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Unable to create the account.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Available only via the signed-in Authority dashboard. Reverify the operator before creating another Authority. */
    static void showAuthorityCreateDialog(Component owner, String authorityUsername, boolean darkMode) {
        int action=GlassDialogs.choose(owner,"Manage Authority Accounts",darkMode,
                new Object[]{"Create a new Authority account or change your own password.",
                        "Keep your Authority password and recovery code private."},
                new String[]{"Create Authority","Change My Password","Close"},0);
        if(action==1){showAuthorityChangeDialog(owner,authorityUsername,darkMode);return;}
        if(action!=0)return;
        JPasswordField current = new JPasswordField(24), next = new JPasswordField(24), repeat = new JPasswordField(24);
        JTextField username = new JTextField(24), phone = new JTextField(24);
        Object[] fields = {
                "Create an additional Authority account",
                "Your current Authority password:", current,
                "New Authority username:", username,
                "New password (8+, uppercase, lowercase, digit, special):", next,
                "Confirm password:", repeat,
                "Phone (optional):", phone
        };
        while (GlassDialogs.confirm(owner,"Create Authority Account",darkMode,"Create Authority",fields)) {
            String u = username.getText().trim(), p = new String(next.getPassword());
            String err = validateCredentials(u, p);
            if (u.contains(":") || u.codePoints().anyMatch(Character::isWhitespace) || "admin".equalsIgnoreCase(u) || !AccountSecurity.validNewPassword(p))
                err = "Reserved username or password has spaces at its ends.";
            if (!p.equals(new String(repeat.getPassword()))) err = "Passwords do not match.";
            if (!err.isEmpty()) {
                JOptionPane.showMessageDialog(owner, err, "Validation Error", JOptionPane.WARNING_MESSAGE);
                continue;
            }
            try {
                if (!AccountSecurity.registerAuthority(authorityUsername, new String(current.getPassword()), u, p, phone.getText().trim())) {
                    JOptionPane.showMessageDialog(owner, "Current Authority password is incorrect or the new username is already in use.", "Not Created", JOptionPane.WARNING_MESSAGE);
                    current.setText("");
                    continue;
                }
                JOptionPane.showMessageDialog(owner, "Authority account created. The new Authority can sign in.", "Account Created", JOptionPane.INFORMATION_MESSAGE);
                return;
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(owner, "Unable to create the Authority account.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
    }

    private static void showAuthorityChangeDialog(Component owner,String authorityUsername,boolean darkMode) {
        JPasswordField current=new JPasswordField(24), next=new JPasswordField(24), repeat=new JPasswordField(24);
        Object[] fields={"Current Authority password:",current,
                "New password (8+, uppercase, lowercase, digit, special):",next,
                "Confirm new password:",repeat};
        while(GlassDialogs.confirm(owner,"Change Authority Password",darkMode,"Continue",fields)){
            String p=new String(next.getPassword()), old=new String(current.getPassword());
            if(!AccountSecurity.validNewPassword(p)||!p.equals(new String(repeat.getPassword()))||p.equals(old.trim())){
                GlassDialogs.message(owner,"Validation Error",darkMode,"Choose a different strong password and confirm it.",true);
                continue;
            }
            String code=PasswordRecovery.newCode();
            JTextField codeField=new JTextField(code,32);codeField.setEditable(false);codeField.selectAll();
            Object[] recovery={"Save your new one-time recovery code somewhere private.",
                    "The new password and recovery code become active together after saving.",codeField};
            if(!GlassDialogs.confirm(owner,"Save Recovery Code",darkMode,"Saved — Change Password",recovery))continue;
            try{
                if(AccountSecurity.changeAuthorityPassword(authorityUsername,old,p,code)){
                    GlassDialogs.message(owner,"Password Changed",darkMode,
                            "Password changed. The old password and previous recovery code no longer work.",false);
                    return;
                }
                GlassDialogs.message(owner,"Not Changed",darkMode,"Current Authority password is incorrect. The shown code is not active.",true);
                current.setText("");
            }catch(SQLException ex){
                GlassDialogs.message(owner,"Database Error",darkMode,"Password could not be changed. The shown code is not active.",true);
                return;
            }
        }
    }

    private void setupFirstAuthority() throws SQLException {
        JPasswordField password=new JPasswordField(24),confirmation=new JPasswordField(24);
        Object[] fields={"Set up the initial Authority account on this computer.",
                "Username: admin","Choose a strong password (8+, uppercase, lowercase, digit, special):",password,
                "Confirm password:",confirmation};
        while(GlassDialogs.confirm(this,"First-run Authority Setup",darkMode,"Continue",fields)){
            String p=new String(password.getPassword());
            if(!AccountSecurity.validNewPassword(p)||!p.equals(new String(confirmation.getPassword()))){
                GlassDialogs.message(this,"Validation Error",darkMode,"Set a strong password and confirm it.",true);continue;
            }
            String code=PasswordRecovery.newCode();
            JTextField recovery=new JTextField(code,32);recovery.setEditable(false);recovery.selectAll();
            if(!GlassDialogs.confirm(this,"Save Recovery Code",darkMode,"Saved — Create Authority",new Object[]{
                    "Save this one-time recovery code somewhere private before creating the account.",recovery}))continue;
            if(AccountSecurity.bootstrapAuthority(p,code)){
                txtUser.setText("admin");txtPass.setText("");lblHint.setText("Authority accounts are managed in the dashboard");
                GlassDialogs.message(this,"Authority created",darkMode,"Your admin account is ready. Sign in with the password you chose.",false);return;
            }
            GlassDialogs.message(this,"Setup unavailable",darkMode,"An Authority account already exists. Please sign in normally.",true);return;
        }
    }

    private void handleLogin() {
        String u = txtUser.getText(), p = new String(txtPass.getPassword());
        try {
            if (isAuthorityMode) {
                if(AccountSecurity.needsInitialAuthority()){
                    setupFirstAuthority();return;
                }
                boolean ok = AccountSecurity.authenticateAuthority(bookingDAO, u, p);
                if (!ok) {
                    JOptionPane.showMessageDialog(this, "Invalid Authority username or password.", "Login Failed", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                offerRecoveryCode(AccountSecurity.authorityKey(u));
                dispose();
                new MainDashboard("admin".equalsIgnoreCase(u.trim()) ? "admin" : u.trim()).setVisible(true);
                return;
            }

            if (u.trim().isEmpty() || p.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Enter your Client username and password.", "Login Failed", JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (!u.trim().contains(":") && ClientPasswordReset.isTemporary(u.trim(), p)) {
                completeClientReset(u.trim(), p);
                return;
            }
            if (u.trim().contains(":") || !bookingDAO.authenticateClient(u, p)) {
                JOptionPane.showMessageDialog(this, "Invalid username or password! Create an account first.", "Login Failed", JOptionPane.ERROR_MESSAGE);
                return;
            }
            dispose();
            new ClientPortalFrame(u.trim()).setVisible(true);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "DB error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void offerRecoveryCode(String storedUsername) {
        try {
            if (PasswordRecovery.hasCode(storedUsername)) return;
            String code = PasswordRecovery.newCode();
            JTextField codeField = new JTextField(code, 31);
            codeField.setEditable(false);
            codeField.selectAll();
            Object[] message = {
                    "Set up password recovery", 
                    "Save this one-time recovery code somewhere private.",
                    "You can use it if you forget your password. It is not sent by email.",
                    codeField,
                    "Choose OK after saving the code, or Cancel to set it up next login."
            };
            if (GlassDialogs.confirm(this,"Recovery Code",darkMode,"Saved",message)) {
                if (!PasswordRecovery.saveCode(storedUsername, code)) {
                    JOptionPane.showMessageDialog(this, "Recovery code already exists or account is unavailable.");
                }
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Recovery setup could not finish. Try again at your next login.",
                    "Recovery Setup", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void completeClientReset(String username,String temporary) throws SQLException {
        JPasswordField next=new JPasswordField(26), confirm=new JPasswordField(26);
        Object[] fields={"Temporary password verified. Set your own new password.",
                "New password:",next,"Confirm new password:",confirm};
        while(GlassDialogs.confirm(this,"Set New Password",darkMode,"Set Password",fields)){
            String password=new String(next.getPassword());
            String error=validateCredentials(username,password);
            if(!password.equals(password.trim())||temporary.equals(password))error="Choose a different password without leading or trailing spaces.";
            if(!password.equals(new String(confirm.getPassword())))error="Passwords do not match.";
            if(!error.isEmpty()){JOptionPane.showMessageDialog(this,error);continue;}
            if(ClientPasswordReset.finish(username,temporary,password)){
                txtPass.setText("");txtUser.setText(username);
                JOptionPane.showMessageDialog(this,"Password changed. Sign in using your new password.");
                return;
            }
            JOptionPane.showMessageDialog(this,"Temporary password expired or was replaced. Request another reset.");
            return;
        }
    }

    private void openForgotPasswordDialog() {
        if(!isAuthorityMode){
            JTextField username=new JTextField(txtUser.getText().trim(),26);
            Object[] fields={"Enter your Client username to request an Admin-assisted password reset.",
                    "Username:",username,"Contact the Authority to verify your identity and receive a temporary password."};
            if(!GlassDialogs.confirm(this,"Request Password Reset",darkMode,"Submit Request",fields))return;
            String u=username.getText().trim();
            if(u.isBlank()||u.contains(":")){JOptionPane.showMessageDialog(this,"Enter a valid Client username.");return;}
            try{
                ClientPasswordReset.request(u);
                JOptionPane.showMessageDialog(this,"If this account exists, your reset request has been submitted. "
                        +"Contact the Authority. After receiving a temporary password, use Login to set a new password.");
            }catch(SQLException ex){JOptionPane.showMessageDialog(this,"Unable to submit the reset request.");}
            return;
        }
        JTextField user = new JTextField(txtUser.getText().trim(), 26);
        JPasswordField code = new JPasswordField(26);
        JPasswordField password = new JPasswordField(26);
        JPasswordField confirm = new JPasswordField(26);
        Object[] fields = {
                "Reset " + (isAuthorityMode ? "Authority" : "Client") + " password",
                "Username:", user, "Saved recovery code:", code,
                "New password (8+ characters, uppercase, lowercase, digit, special):", password,
                "Confirm new password:", confirm,
                "No recovery code? A code must be saved at a previous successful login."
        };
        while (GlassDialogs.confirm(this,"Forgot Password",darkMode,"Reset Password",fields)) {
            String u = user.getText().trim();
            String newPass = new String(password.getPassword());
            String repeated = new String(confirm.getPassword());
            String err = validateCredentials(u, newPass);
            if (u.contains(":") || !newPass.equals(newPass.trim())) {
                err = "Username cannot contain a colon, and password cannot start or end with spaces.";
            }
            if (!newPass.equals(repeated)) err = "Passwords do not match.";
            if (!err.isEmpty()) {
                JOptionPane.showMessageDialog(this, err, "Validation Error", JOptionPane.WARNING_MESSAGE);
                continue;
            }
            try {
                if (PasswordRecovery.reset(AccountSecurity.authorityKey(u),
                        new String(code.getPassword()).trim(), newPass)) {
                    txtUser.setText(u);
                    txtPass.setText("");
                    JOptionPane.showMessageDialog(this, "Password reset. Sign in with your new password. "
                            + "A new recovery code will be offered after login.", "Password Updated", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
                JOptionPane.showMessageDialog(this, "Invalid or already used recovery code. "
                        + "The initial demo admin has no recovery code until its password is changed.", "Reset Failed", JOptionPane.WARNING_MESSAGE);
                code.setText("");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Password reset could not be completed.", "Database Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
    }

    private static String validateCredentials(String username, String password) {
        StringBuilder errorMessage = new StringBuilder();

        try {
            if (username == null || username.isEmpty() || !Character.isLetter(username.charAt(0))) {
                throw new UsernameFirstLetterException("Username's 1st letter must be an alphabet!");
            }
        } catch (UsernameFirstLetterException e) {
            errorMessage.append("Username Exception:\n").append(e.getMessage()).append("\n\n");
        }

        try {
            if (username != null && username.contains(" ")) {
                throw new UsernameContainsSpaceException("Username can't contain space!");
            }
        } catch (UsernameContainsSpaceException e) {
            errorMessage.append("Username Exception:\n").append(e.getMessage()).append("\n\n");
        }

        try {
            if (!wordLengthChecker(password, 8)) {
                throw new PasswordLengthException("Password must be at least 8 characters long!");
            }
        } catch (PasswordLengthException e) {
            errorMessage.append("Password Exception:\n").append(e.getMessage()).append("\n\n");
        }

        try {
            if (!wordCharChecker(password, 'A', 'Z')) {
                throw new PasswordNoCapitalLetterException("Password must contain at least one capital letter!");
            }
        } catch (PasswordNoCapitalLetterException e) {
            errorMessage.append("Password Exception:\n").append(e.getMessage()).append("\n\n");
        }

        try {
            if (!wordCharChecker(password, 'a', 'z')) {
                throw new PasswordNoSmallLetterException("Password must contain at least one small letter!");
            }
        } catch (PasswordNoSmallLetterException e) {
            errorMessage.append("Password Exception:\n").append(e.getMessage()).append("\n\n");
        }

        try {
            if (!wordCharChecker(password, '0', '9')) {
                throw new PasswordNoDigitException("Password must contain at least one digit!");
            }
        } catch (PasswordNoDigitException e) {
            errorMessage.append("Password Exception:\n").append(e.getMessage()).append("\n\n");
        }

        try {
            if (!wordSpecialCharChecker(password)) {
                throw new PasswordNoSpecialCharException("Password must contain at least one special character!");
            }
        } catch (PasswordNoSpecialCharException e) {
            errorMessage.append("Password Exception:\n").append(e.getMessage()).append("\n");
        }

        return errorMessage.toString().trim();
    }

    private static boolean wordLengthChecker(String word, int minLength) {
        return word != null && word.length() >= minLength;
    }

    private static boolean wordCharChecker(String word, char minChar, char maxChar) {
        if (word == null) return false;
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            if (ch >= minChar && ch <= maxChar) {
                return true;
            }
        }
        return false;
    }

    private static boolean wordSpecialCharChecker(String word) {
        if (word == null) return false;
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            if (!((ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9'))) {
                return true;
            }
        }
        return false;
    }

    private JLabel label(String text, int size, int style, Color fg) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("SansSerif", style, size));
        l.setForeground(fg);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JButton button(String text, int w, int h, Color bg, Color fg) {
        JButton b = GlassTheme.button(text, darkMode, bg != null ? "primary" : "secondary", false, null);
        b.setPreferredSize(new Dimension(w, h));
        b.setFont(new Font("SansSerif", Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return b;
    }

    public static void main(String[] args) {
        new BookingDAO();
        showLoginWindow();
    }
}
