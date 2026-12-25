package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.database.DatabaseHelper;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Offline payment claims. Only Authority review updates a confirmed booking's balance. */
final class PaymentRequests {
    private PaymentRequests() {}
    private static final Set<String> METHODS = Set.of("bKash", "Nagad", "Bank Transfer", "Cash");
    private static final double EPSILON = 0.0000001;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    record Request(long id, long clientAccountId, int bookingId, String username,
                   String method, double amount, String reference, long submittedAt,
                   String state, Long reviewedAt) {}

    private static Connection connect() throws SQLException {
        Connection c = DatabaseHelper.connect();
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA busy_timeout=5000");
            s.execute("""
                    CREATE TABLE IF NOT EXISTS payment_requests (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        client_account_id INTEGER NOT NULL,
                        booking_id INTEGER NOT NULL,
                        method TEXT NOT NULL,
                        amount REAL NOT NULL CHECK(amount > 0),
                        reference TEXT NOT NULL DEFAULT '',
                        submitted_at INTEGER NOT NULL,
                        status TEXT NOT NULL DEFAULT 'Pending' CHECK(status IN ('Pending','Approved','Rejected')),
                        reviewed_at INTEGER
                    )
                    """);
            // One outstanding claim for a booking; previously rejected claims remain in history.
            s.execute("CREATE UNIQUE INDEX IF NOT EXISTS payment_pending_booking ON payment_requests(booking_id) WHERE status='Pending'");
            s.execute("""
                    CREATE UNIQUE INDEX IF NOT EXISTS payment_transaction_reference
                    ON payment_requests(method, lower(reference))
                    WHERE method <> 'Cash' AND reference <> '' AND status IN ('Pending','Approved')
                    """);
            return c;
        } catch (SQLException e) {
            try { c.close(); } catch (SQLException ignored) {}
            throw e;
        }
    }

    private static double validAmount(double amount) throws SQLException {
        if (!Double.isFinite(amount) || amount <= 0)
            throw new SQLException("Enter a finite amount greater than zero.");
        try { return BigDecimal.valueOf(amount).setScale(2, RoundingMode.UNNECESSARY).doubleValue(); }
        catch (ArithmeticException e) { throw new SQLException("Use at most two decimal places for BDT amounts."); }
    }

    private static double due(Connection c,long accountId,int bookingId) throws SQLException {
        String sql = """
                SELECT b.total_amount, b.paid_amount FROM bookings b
                JOIN client_accounts a ON a.id=b.client_account_id
                WHERE b.booking_id=? AND b.client_account_id=? AND lower(a.username) NOT LIKE 'auth:%'
                """;
        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1,bookingId); p.setLong(2,accountId);
            try(ResultSet r=p.executeQuery()){
                if(!r.next())throw new SQLException("Booking unavailable for this client account.");
                double total=r.getDouble(1),paid=r.getDouble(2);
                if(!Double.isFinite(total)||!Double.isFinite(paid)||total<0||paid<0||paid>total+EPSILON)
                    throw new SQLException("The booking's balance is invalid. Ask Authority to review it.");
                return Math.max(0,total-paid);
            }
        }
    }

    static long submit(long clientAccountId,int bookingId,String method,double amount,String ref) throws SQLException {
        if(clientAccountId<=0||bookingId<=0)throw new SQLException("Select a confirmed booking belonging to your account.");
        amount=validAmount(amount);
        if(method==null||!METHODS.contains(method))throw new SQLException("Choose a valid payment method.");
        ref=ref==null?"":ref.trim();
        if(!"Cash".equals(method)&&ref.isEmpty())throw new SQLException("A transaction reference is required for electronic payments.");
        if(ref.length()>200)throw new SQLException("Keep transaction reference or cash note within 200 characters.");

        try(Connection c=connect()){
            c.setAutoCommit(false);
            try{
                if(amount>due(c,clientAccountId,bookingId)+EPSILON)
                    throw new SQLException("Amount exceeds the booking's remaining due.");
                try(PreparedStatement p=c.prepareStatement("SELECT id FROM payment_requests WHERE booking_id=? AND status='Pending'")){
                    p.setInt(1,bookingId);
                    try(ResultSet r=p.executeQuery()){
                        if(r.next())throw new SQLException("This booking already has a payment awaiting Authority verification.");
                    }
                }
                if(!"Cash".equals(method)){
                    try(PreparedStatement p=c.prepareStatement("SELECT id FROM payment_requests WHERE method=? AND lower(reference)=lower(?) AND status IN ('Pending','Approved')")){
                        p.setString(1,method);p.setString(2,ref);
                        try(ResultSet r=p.executeQuery()){
                            if(r.next())throw new SQLException("That transaction reference was already submitted or verified.");
                        }
                    }
                }

                try(PreparedStatement p=c.prepareStatement("""
                        INSERT INTO payment_requests(client_account_id,booking_id,method,amount,reference,submitted_at,status)
                        VALUES (?,?,?,?,?,?,'Pending')
                        """)){
                    p.setLong(1,clientAccountId);p.setInt(2,bookingId);p.setString(3,method);
                    p.setDouble(4,amount);p.setString(5,ref);p.setLong(6,Instant.now().getEpochSecond());
                    p.executeUpdate();
                }
                long id;
                try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT last_insert_rowid()")){
                    if(!r.next())throw new SQLException("Payment request was not saved.");
                    id=r.getLong(1);
                }
                c.commit();return id;
            }catch(SQLException e){c.rollback();throw e;}
        }
    }

    static int pendingCount() throws SQLException {
        try(Connection c=connect();Statement s=c.createStatement();
            ResultSet r=s.executeQuery("SELECT COUNT(*) FROM payment_requests WHERE status='Pending'")){
            return r.next()?r.getInt(1):0;
        }
    }

    static String status(long accountId,int bookingId) throws SQLException {
        List<Request> requests=history(accountId,bookingId);
        if(requests.isEmpty())return "";
        return displayStatus(requests.get(0).state());
    }

    static List<Request> history(long accountId,int bookingId) throws SQLException {
        if(accountId<=0||bookingId<=0)return List.of();
        String sql="""
                SELECT p.*, COALESCE(a.username,'') AS username FROM payment_requests p
                JOIN bookings b ON b.booking_id=p.booking_id AND b.client_account_id=p.client_account_id
                JOIN client_accounts a ON a.id=p.client_account_id
                WHERE p.client_account_id=? AND p.booking_id=? AND b.client_account_id=?
                AND lower(a.username) NOT LIKE 'auth:%' ORDER BY p.id DESC
                """;
        try(Connection c=connect();PreparedStatement p=c.prepareStatement(sql)){
            p.setLong(1,accountId);p.setInt(2,bookingId);p.setLong(3,accountId);
            try(ResultSet r=p.executeQuery()){return readRequests(r);}
        }
    }

    private static List<Request> allRequests() throws SQLException {
        try(Connection c=connect();Statement s=c.createStatement();ResultSet r=s.executeQuery("""
                SELECT p.*, COALESCE(a.username,'') AS username FROM payment_requests p
                LEFT JOIN client_accounts a ON a.id=p.client_account_id
                ORDER BY CASE WHEN p.status='Pending' THEN 0 ELSE 1 END, p.id DESC
                """)){return readRequests(r);}
    }

    private static List<Request> readRequests(ResultSet r) throws SQLException {
        List<Request> rows=new ArrayList<>();
        while(r.next()){
            long reviewed=r.getLong("reviewed_at");Long review=r.wasNull()?null:reviewed;
            rows.add(new Request(r.getLong("id"),r.getLong("client_account_id"),r.getInt("booking_id"),
                    r.getString("username"),r.getString("method"),r.getDouble("amount"),r.getString("reference"),
                    r.getLong("submitted_at"),r.getString("status"),review));
        }
        return rows;
    }

    static void approve(long requestId) throws SQLException {
        try(Connection c=connect()){
            c.setAutoCommit(false);
            try{
                long accountId; int bookingId; double amount;
                try(PreparedStatement p=c.prepareStatement("SELECT client_account_id,booking_id,amount FROM payment_requests WHERE id=? AND status='Pending'")){
                    p.setLong(1,requestId);
                    try(ResultSet r=p.executeQuery()){
                        if(!r.next())throw new SQLException("This request is no longer pending.");
                        accountId=r.getLong(1);bookingId=r.getInt(2);amount=validAmount(r.getDouble(3));
                    }
                }
                if(amount>due(c,accountId,bookingId)+EPSILON)
                    throw new SQLException("Remaining due changed. Reject this request and ask the client to submit the correct amount.");
                // Guard the exact owner, ID and remaining balance at the write itself.
                try(PreparedStatement p=c.prepareStatement("""
                        UPDATE bookings SET paid_amount=CASE
                            WHEN ABS(total_amount-(COALESCE(paid_amount,0)+?))<=0.0000001 THEN total_amount
                            ELSE COALESCE(paid_amount,0)+? END
                        WHERE booking_id=? AND client_account_id=?
                        AND total_amount-COALESCE(paid_amount,0)>=?-0.0000001
                        """)){
                    p.setDouble(1,amount);p.setDouble(2,amount);p.setInt(3,bookingId);
                    p.setLong(4,accountId);p.setDouble(5,amount);
                    if(p.executeUpdate()!=1)throw new SQLException("Booking ownership or balance changed. No payment was recorded.");
                }
                mark(c,requestId,"Approved");
                c.commit();
            }catch(SQLException e){c.rollback();throw e;}
        }
    }

    private static void mark(Connection c,long id,String outcome) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("UPDATE payment_requests SET status=?,reviewed_at=? WHERE id=? AND status='Pending'")){
            p.setString(1,outcome);p.setLong(2,Instant.now().getEpochSecond());p.setLong(3,id);
            if(p.executeUpdate()!=1)throw new SQLException("This request has already been reviewed.");
        }
    }

    static void reject(long requestId) throws SQLException {
        try(Connection c=connect()){mark(c,requestId,"Rejected");}
    }

    private static String displayStatus(String s) {
        return "Pending".equals(s)?"Pending verification":s;
    }

    private static String when(long seconds) {
        return DATE.format(Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()));
    }

    /** MainDashboard Authority entry point; payment verification is manual, not an online gateway. */
    static void showAdminDialog(JFrame owner,boolean dark,Runnable onChange) {
        JDialog dialog=new JDialog(owner,"Payment Verification",true);
        dialog.setSize(1040,500);dialog.setMinimumSize(new Dimension(720,420));dialog.setLocationRelativeTo(owner);
        JPanel root=GlassTheme.backdrop(dark,new BorderLayout(0,12));
        root.setBorder(BorderFactory.createEmptyBorder(18,18,18,18));
        JPanel header=GlassTheme.panel(dark,new GridLayout(2,1,0,5),12,16,12,16);
        JLabel title=new JLabel("Payment Verification");
        title.setFont(new Font("SansSerif",Font.BOLD,20));title.setForeground(GlassTheme.ink(dark));
        JLabel hint=new JLabel("Confirm receipt externally before approving. ClientHub does not transfer money.");
        hint.setFont(new Font("SansSerif",Font.PLAIN,12));hint.setForeground(GlassTheme.muted(dark));
        header.add(title);header.add(hint);root.add(header,BorderLayout.NORTH);

        DefaultTableModel model=new DefaultTableModel(
                new String[]{"Request","Client","Booking","Method","Amount (BDT)","Reference / Note","Submitted","Status","Reviewed"},0){
            @Override public boolean isCellEditable(int row,int column){return false;}
        };
        JTable table=new JTable(model);
        GlassTheme.table(table,dark,new int[]{78,105,84,108,105,150,134,135,134},true);
        table.setDefaultRenderer(Object.class,GlassTheme.renderer(dark,-1,4,4,0));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        root.add(GlassTheme.premiumTableScroll(table,dark),BorderLayout.CENTER);
        List<Request> rows=new ArrayList<>();
        Runnable reload=()->{
            try{
                rows.clear();rows.addAll(allRequests());model.setRowCount(0);
                for(Request r:rows)model.addRow(new Object[]{"PAY-"+r.id(),r.username().isEmpty()?"Account removed":r.username(),
                        "BK-"+r.bookingId(),r.method(),String.format(Locale.US,"%.2f",r.amount()),r.reference(),
                        when(r.submittedAt()),displayStatus(r.state()),r.reviewedAt()==null?"—":when(r.reviewedAt())});
            }catch(SQLException ex){GlassDialogs.message(dialog,"Payment Verification",dark,"Unable to load payment requests: "+ex.getMessage(),true);}
        };

        JButton approve=GlassTheme.button("Verify & Record Payment",dark,"primary",false,null);
        JButton reject=GlassTheme.button("Reject Claim",dark,"danger",false,null);
        JButton close=GlassTheme.button("Close",dark,"secondary",false,null);
        Runnable updateButtons=()->{
            int row=table.getSelectedRow();
            boolean pending=row>=0&&row<rows.size()&&"Pending".equals(rows.get(table.convertRowIndexToModel(row)).state());
            approve.setEnabled(pending);reject.setEnabled(pending);
        };
        table.getSelectionModel().addListSelectionListener(e->updateButtons.run());
        approve.addActionListener(e->{
            int row=table.getSelectedRow();if(row<0)return;
            Request r=rows.get(table.convertRowIndexToModel(row));
            if(!GlassDialogs.confirm(dialog,"Verify Payment",dark,"Verify & Record",new Object[]{"Have you independently confirmed receipt of this payment?",String.format(Locale.US,"BDT %.2f via %s — BK-%d",r.amount(),r.method(),r.bookingId()),"Reference: "+r.reference(),"Approval updates this booking’s recorded balance."}))return;
            try{
                approve(r.id());reload.run();updateButtons.run();if(onChange!=null)onChange.run();
                GlassDialogs.message(dialog,"Payment verified",dark,"Payment verified and recorded.",false);
            }catch(SQLException ex){GlassDialogs.message(dialog,"Payment not recorded",dark,ex.getMessage(),true);reload.run();updateButtons.run();}
        });
        reject.addActionListener(e->{
            int row=table.getSelectedRow();if(row<0)return;
            Request r=rows.get(table.convertRowIndexToModel(row));
            if(!GlassDialogs.confirm(dialog,"Reject payment claim",dark,"Reject",new Object[]{"Reject this claim? Booking balance will not change."}))return;
            try{reject(r.id());reload.run();updateButtons.run();if(onChange!=null)onChange.run();}
            catch(SQLException ex){GlassDialogs.message(dialog,"Unable to reject claim",dark,ex.getMessage(),true);reload.run();updateButtons.run();}
        });
        close.addActionListener(e->dialog.dispose());
        JPanel bottom=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));bottom.setOpaque(false);
        bottom.add(approve);bottom.add(reject);bottom.add(close);root.add(bottom,BorderLayout.SOUTH);
        dialog.setContentPane(root);reload.run();updateButtons.run();dialog.setVisible(true);
    }
}
