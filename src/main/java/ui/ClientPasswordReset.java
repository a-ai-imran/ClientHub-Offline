package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.database.DatabaseHelper;
import com.bookingmanager.bookingmanager.database.PasswordSecurity;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Client reset requests, reviewed by an authenticated Authority on the same local database. */
final class ClientPasswordReset {
    private ClientPasswordReset() {}
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long VALID_SECONDS = 1800;

    private static String hash(String value) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    private static long now() { return Instant.now().getEpochSecond(); }
    private static boolean client(String name) {
        return name != null && !name.isBlank() && !name.contains(":");
    }
    private static void ensure(Connection conn) throws SQLException {
        try (Statement stmt=conn.createStatement()) {
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS client_password_resets ("
                    +"account_id INTEGER PRIMARY KEY, requested_at INTEGER NOT NULL, "
                    +"temporary_hash TEXT, expires_at INTEGER NOT NULL DEFAULT 0, "
                    +"FOREIGN KEY(account_id) REFERENCES client_accounts(id) ON DELETE CASCADE)");
        }
    }
    static void request(String username) throws SQLException {
        if (!client(username)) return;
        try (Connection conn=DatabaseHelper.connect()) {
            ensure(conn);
            try (PreparedStatement stmt=conn.prepareStatement(
                    "INSERT INTO client_password_resets(account_id,requested_at) "
                    +"SELECT id,? FROM client_accounts WHERE username=? AND instr(username,':')=0 "
                    +"ON CONFLICT(account_id) DO UPDATE SET requested_at=excluded.requested_at, "
                    +"temporary_hash=NULL, expires_at=0 WHERE client_password_resets.temporary_hash IS NOT NULL "
                    +"AND client_password_resets.expires_at<=?")) {
                stmt.setLong(1,now());stmt.setString(2,username);stmt.setLong(3,now());stmt.executeUpdate();
            }
        }
    }
    record Request(int id,String username,String phone,long requestedAt,String state) {}
    static List<Request> requests() throws SQLException {
        List<Request> result=new ArrayList<>();
        try(Connection conn=DatabaseHelper.connect()) {
            ensure(conn);
            try(PreparedStatement stmt=conn.prepareStatement(
                    "SELECT a.id,a.username,a.phone,r.requested_at,r.temporary_hash,r.expires_at "
                    +"FROM client_password_resets r JOIN client_accounts a ON a.id=r.account_id "
                    +"WHERE instr(a.username,':')=0 ORDER BY r.requested_at DESC");
                ResultSet rs=stmt.executeQuery()) {
                while(rs.next()) {
                    String state=rs.getString(5)==null?"Pending":rs.getLong(6)<=now()?"Expired":"Issued";
                    result.add(new Request(rs.getInt(1),rs.getString(2),rs.getString(3),rs.getLong(4),state));
                }
            }
        }
        return result;
    }
    static int pendingCount() throws SQLException {
        int count=0;for(Request r:requests()) if(!"Issued".equals(r.state()))count++;return count;
    }

    // Invoked from the authenticated Authority's request dialog after in-person verification.
    static String issue(int id) throws SQLException {
        byte[] random=new byte[18];RANDOM.nextBytes(random);
        String temporary="T!a7-"+Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        try(Connection conn=DatabaseHelper.connect()) {
            ensure(conn);
            try(PreparedStatement stmt=conn.prepareStatement(
                    "UPDATE client_password_resets SET temporary_hash=?,expires_at=? "
                    +"WHERE account_id=? AND account_id IN (SELECT id FROM client_accounts WHERE instr(username,':')=0)")) {
                stmt.setString(1,hash(temporary));stmt.setLong(2,now()+VALID_SECONDS);stmt.setInt(3,id);
                return stmt.executeUpdate()==1?temporary:null;
            }
        }
    }
    static boolean isTemporary(String username,String password) throws SQLException {
        if(!client(username)||password==null)return false;
        try(Connection conn=DatabaseHelper.connect()) {
            ensure(conn);
            try(PreparedStatement stmt=conn.prepareStatement(
                    "SELECT 1 FROM client_password_resets r JOIN client_accounts a ON a.id=r.account_id "
                    +"WHERE a.username=? AND r.temporary_hash=? AND r.expires_at>?")) {
                stmt.setString(1,username);stmt.setString(2,hash(password));stmt.setLong(3,now());
                try(ResultSet rs=stmt.executeQuery()){return rs.next();}
            }
        }
    }
    static boolean finish(String username,String temporary,String password) throws SQLException {
        if(!client(username)||temporary==null||!AccountSecurity.validNewPassword(password)||temporary.equals(password))return false;
        try(Connection conn=DatabaseHelper.connect()) {
            ensure(conn);conn.setAutoCommit(false);
            try(PreparedStatement consume=conn.prepareStatement(
                    "DELETE FROM client_password_resets WHERE account_id=(SELECT id FROM client_accounts WHERE username=?) "
                    +"AND temporary_hash=? AND expires_at>?");
                PreparedStatement update=conn.prepareStatement("UPDATE client_accounts SET password=? WHERE username=?")) {
                consume.setString(1,username);consume.setString(2,hash(temporary));consume.setLong(3,now());
                if(consume.executeUpdate()!=1){conn.rollback();return false;}
                update.setString(1,PasswordSecurity.encode(password));update.setString(2,username);
                if(update.executeUpdate()!=1){conn.rollback();return false;}
                // Invalidate the previous version's client recovery code, if it exists.
                try(Statement stmt=conn.createStatement()) {
                    stmt.executeUpdate("CREATE TABLE IF NOT EXISTS account_recovery (account_id INTEGER PRIMARY KEY,code_hash TEXT NOT NULL)");
                }
                try(PreparedStatement stmt=conn.prepareStatement(
                        "DELETE FROM account_recovery WHERE account_id=(SELECT id FROM client_accounts WHERE username=?)")){
                    stmt.setString(1,username);stmt.executeUpdate();
                }
                conn.commit();return true;
            }catch(SQLException ex){conn.rollback();throw ex;}
        }
    }
    static void dismiss(int id) throws SQLException {
        try(Connection conn=DatabaseHelper.connect()){
            ensure(conn);
            try(PreparedStatement stmt=conn.prepareStatement("DELETE FROM client_password_resets WHERE account_id=?")){
                stmt.setInt(1,id);stmt.executeUpdate();
            }
        }
    }
    static void showAdminDialog(JFrame owner,boolean dark,Runnable refresh) {
        JDialog dialog=new JDialog(owner,"Password Reset Requests",true);
        dialog.setSize(800,470);dialog.setMinimumSize(new Dimension(645,420));dialog.setLocationRelativeTo(owner);
        JPanel root=GlassTheme.backdrop(dark,new BorderLayout(0,12));
        root.setBorder(BorderFactory.createEmptyBorder(18,18,18,18));
        JLabel title=new JLabel("Client Password Reset Requests");
        title.setFont(new Font("SansSerif",Font.BOLD,20));title.setForeground(GlassTheme.ink(dark));
        JLabel hint=new JLabel("Verify the client's identity before issuing a temporary password.");
        hint.setForeground(GlassTheme.muted(dark));
        JPanel header=new JPanel(new GridLayout(2,1,0,5));header.setOpaque(false);header.add(title);header.add(hint);
        root.add(header,BorderLayout.NORTH);
        DefaultTableModel model=new DefaultTableModel(new String[]{"Username","Registered phone","Requested","Status"},0){
            @Override public boolean isCellEditable(int row,int column){return false;}
        };
        JTable table=new JTable(model);GlassTheme.table(table,dark,new int[]{140,160,190,110},true);
        table.setDefaultRenderer(Object.class,GlassTheme.renderer(dark,-1,-1,-1,0));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        root.add(GlassTheme.roundedTableScroll(table,dark),BorderLayout.CENTER);
        List<Request> rows=new ArrayList<>();
        Runnable reload=()->{
            try {
                rows.clear();rows.addAll(requests());model.setRowCount(0);
                for(Request r:rows)model.addRow(new Object[]{r.username(),r.phone()==null?"":r.phone(),
                        Instant.ofEpochSecond(r.requestedAt()).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().withNano(0).toString().replace('T',' '),r.state()});
            }catch(SQLException ex){JOptionPane.showMessageDialog(dialog,"Unable to load requests.");}
        };
        JButton issue=GlassTheme.button("Issue Temporary Password",dark,"primary",false,null);
        issue.addActionListener(e->{
            int row=table.getSelectedRow();if(row<0){JOptionPane.showMessageDialog(dialog,"Select a client request.");return;}
            Request selected=rows.get(table.convertRowIndexToModel(row));
            if(!GlassDialogs.confirm(dialog,"Confirm identity",dark,"Issue Password",new Object[]{
                    "Have you verified this client's identity?",
                    "Issuing a new temporary password invalidates any previous temporary password.",
                    "Share it directly with the verified client; it expires in 30 minutes."}))return;
            try{
                String code=issue(selected.id());
                if(code==null){JOptionPane.showMessageDialog(dialog,"Request no longer exists.");reload.run();return;}
                JTextField field=new JTextField(code,32);field.setEditable(false);field.selectAll();
                GlassDialogs.choose(dialog,"Temporary Password",dark,new Object[]{"Temporary password for "+selected.username(),field,
                        "Give this directly to the verified client. Expires in 30 minutes. It is shown only now."},
                        new String[]{"Close"},0);
                reload.run();refresh.run();
            }catch(SQLException ex){JOptionPane.showMessageDialog(dialog,"Unable to issue temporary password.");}
        });
        JButton reject=GlassTheme.button("Dismiss",dark,"secondary",false,null);
        reject.addActionListener(e->{
            int row=table.getSelectedRow();if(row<0)return;
            if(!GlassDialogs.confirm(dialog,"Dismiss request",dark,"Dismiss",new Object[]{
                    "Dismiss this reset request and invalidate any issued temporary password?"}))return;
            try{dismiss(rows.get(table.convertRowIndexToModel(row)).id());reload.run();refresh.run();}
            catch(SQLException ex){JOptionPane.showMessageDialog(dialog,"Unable to dismiss request.");}
        });
        JButton close=GlassTheme.button("Close",dark,"secondary",false,null);close.addActionListener(e->dialog.dispose());
        JPanel bottom=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));bottom.setOpaque(false);
        bottom.add(issue);bottom.add(reject);bottom.add(close);root.add(bottom,BorderLayout.SOUTH);
        dialog.setContentPane(root);reload.run();dialog.setVisible(true);
    }
}
