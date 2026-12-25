package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.database.BookingDAO;
import com.bookingmanager.bookingmanager.database.DatabaseHelper;
import model.CommercialEvent;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Local, persistent client booking requests; ownership and approval are database-backed. */
public class BookingWorkflowManager {
    private static final File LEGACY_FILE=new File("data/clienthub_requests.ser");
    /** Kept serial-compatible with the old request file. Never modifies that file. */
    public static class PendingRequest implements Serializable {
        private static final long serialVersionUID=1L;
        public final String requestId,clientName,phone,serviceType,eventDate,notes;
        public double proposedAmount,paidAmount;
        public String status;
        public Long clientAccountId;public Integer bookingId;
        public PendingRequest(String name,String phone,String service,String date,String notes,double proposed){
            this("REQ-"+UUID.randomUUID(),name,phone,service,date,notes,proposed,0,"Requested");
        }
        public PendingRequest(String id,String name,String phone,String service,String date,String notes,double proposed,double paid,String status){
            requestId=id;clientName=name;this.phone=phone;serviceType=service;eventDate=date;this.notes=notes;proposedAmount=proposed;paidAmount=paid;this.status=status;
        }
        public double getDueAmount(){return Math.max(0,proposedAmount-paidAmount);}
        public String getPaymentStatus(){return "Requested".equals(status)?"Pending":status;}
        public String displayId(){return requestId.length()>12?requestId.substring(0,12):requestId;}
        public String summary(){return clientName+" ("+serviceType+" - "+eventDate+")";}
    }
    private static synchronized void ensureSchema(Connection c)throws SQLException {
        try(Statement s=c.createStatement()){
            s.executeUpdate("CREATE TABLE IF NOT EXISTS booking_requests(request_id TEXT PRIMARY KEY,client_account_id INTEGER REFERENCES client_accounts(id),client_name TEXT NOT NULL,phone TEXT NOT NULL,service_type TEXT NOT NULL,event_date TEXT NOT NULL,notes TEXT,proposed_amount REAL NOT NULL,legacy_paid REAL NOT NULL DEFAULT 0,status TEXT NOT NULL,booking_id INTEGER,created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            s.executeUpdate("CREATE INDEX IF NOT EXISTS idx_request_owner ON booking_requests(client_account_id,status)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS clienthub_migrations(name TEXT PRIMARY KEY)");
        }
        try(PreparedStatement s=c.prepareStatement("SELECT 1 FROM clienthub_migrations WHERE name='legacy_booking_requests_v1'");ResultSet rs=s.executeQuery()){if(rs.next())return;}
        if(LEGACY_FILE.isFile()){
            List<PendingRequest> legacy=new ArrayList<>();
            try(ObjectInputStream input=new ObjectInputStream(new FileInputStream(LEGACY_FILE))){
                input.setObjectInputFilter(info->{
                    if(info.depth()>20||info.references()>100000||info.streamBytes()>20*1024*1024)return ObjectInputFilter.Status.REJECTED;
                    Class<?> type=info.serialClass();if(type==null)return ObjectInputFilter.Status.UNDECIDED;
                    if(type==PendingRequest.class||type==ArrayList.class||type==String.class||type==Long.class||type==Integer.class||type==Number.class||type==Object[].class||type.isPrimitive())return ObjectInputFilter.Status.ALLOWED;
                    return ObjectInputFilter.Status.REJECTED;
                });
                Object data=input.readObject();if(!(data instanceof List<?> list))throw new IOException("Invalid legacy request file.");
                for(Object item:list)if(item instanceof PendingRequest req)legacy.add(req);
            }catch(IOException|ClassNotFoundException ex){throw new SQLException("Could not migrate the old request file. It has been left untouched.",ex);}
            try(PreparedStatement ins=c.prepareStatement("INSERT OR IGNORE INTO booking_requests(request_id,client_name,phone,service_type,event_date,notes,proposed_amount,legacy_paid,status) VALUES(?,?,?,?,?,?,?,?,?)")){
                for(PendingRequest r:legacy){
                    if(r.requestId==null)continue;
                    ins.setString(1,r.requestId);ins.setString(2,nvl(r.clientName));ins.setString(3,nvl(r.phone));ins.setString(4,nvl(r.serviceType));ins.setString(5,nvl(r.eventDate));ins.setString(6,nvl(r.notes));
                    ins.setDouble(7,Double.isFinite(r.proposedAmount)?Math.max(0,r.proposedAmount):0);
                    ins.setDouble(8,Double.isFinite(r.paidAmount)?Math.max(0,r.paidAmount):0);
                    ins.setString(9,r.requestId.startsWith("PAY-")?"Legacy payment record":"Requested");ins.executeUpdate();
                }
            }
        }
        try(Statement st=c.createStatement()){st.executeUpdate("INSERT OR IGNORE INTO clienthub_migrations(name) VALUES('legacy_booking_requests_v1')");}
    }
    private static String nvl(String s){return s==null?"":s;}
    private static PendingRequest row(ResultSet r)throws SQLException {
        PendingRequest out=new PendingRequest(r.getString("request_id"),r.getString("client_name"),r.getString("phone"),r.getString("service_type"),r.getString("event_date"),r.getString("notes"),r.getDouble("proposed_amount"),r.getDouble("legacy_paid"),r.getString("status"));
        long owner=r.getLong("client_account_id");out.clientAccountId=r.wasNull()?null:owner;
        int booking=r.getInt("booking_id");out.bookingId=r.wasNull()?null:booking;return out;
    }
    public static void submit(long accountId,PendingRequest r)throws SQLException {
        if(accountId<=0||r.clientName.isBlank()||r.phone.isBlank()||r.serviceType.isBlank())throw new SQLException("Client name, contact and service are required.");
        if(!Double.isFinite(r.proposedAmount)||r.proposedAmount<=0)throw new SQLException("Enter a valid positive proposed amount.");
        LocalDate date;
        try{date=LocalDate.parse(r.eventDate);if(!date.toString().equals(r.eventDate)||date.isBefore(LocalDate.now()))throw new IllegalArgumentException();}
        catch(Exception ex){throw new SQLException("Select a valid date today or later.");}
        try(Connection c=DatabaseHelper.connect()){
            ensureSchema(c);BookingDAO.validateClientOwner(c,accountId);
            // One atomic conditional insert rejects already-booked dates and duplicate pending requests by this account.
            String sql="INSERT INTO booking_requests(request_id,client_account_id,client_name,phone,service_type,event_date,notes,proposed_amount,status) SELECT ?,?,?,?,?,?,?,?,'Requested' WHERE NOT EXISTS(SELECT 1 FROM bookings WHERE event_date=?) AND NOT EXISTS(SELECT 1 FROM booking_requests WHERE client_account_id=? AND event_date=? AND status='Requested')";
            try(PreparedStatement s=c.prepareStatement(sql)){
                s.setString(1,r.requestId);s.setLong(2,accountId);s.setString(3,r.clientName);s.setString(4,r.phone);s.setString(5,r.serviceType);s.setString(6,date.toString());s.setString(7,nvl(r.notes));s.setDouble(8,r.proposedAmount);s.setString(9,date.toString());s.setLong(10,accountId);s.setString(11,date.toString());
                if(s.executeUpdate()!=1)throw new SQLException("Date already booked, or you already requested this date.");
            }
        }
    }
    public static List<PendingRequest> getPendingRequests()throws SQLException {return read("status='Requested'",null);}
    public static List<PendingRequest> getClientRequests(long accountId)throws SQLException {
        if(accountId<=0)return List.of();
        return read("client_account_id=? AND status<>'Approved'",accountId);
    }
    private static List<PendingRequest> read(String filter,Long owner)throws SQLException {
        try(Connection c=DatabaseHelper.connect()){
            ensureSchema(c);
            try(PreparedStatement s=c.prepareStatement("SELECT * FROM booking_requests WHERE "+filter+" ORDER BY created_at,request_id")){
                if(owner!=null)s.setLong(1,owner);try(ResultSet r=s.executeQuery()){List<PendingRequest> list=new ArrayList<>();while(r.next())list.add(row(r));return list;}
            }
        }
    }
    public static List<String> getPendingRequestSummaries()throws SQLException {return getPendingRequests().stream().map(PendingRequest::summary).toList();}

    public static int approve(BookingDAO dao,String requestId,Long selectedOwner,double total)throws Exception {
        if(!Double.isFinite(total)||total<=0)throw new SQLException("Enter a valid positive budget.");
        try(Connection c=DatabaseHelper.connect()){
            ensureSchema(c);c.setAutoCommit(false);
            try{
                PendingRequest r;
                try(PreparedStatement s=c.prepareStatement("SELECT * FROM booking_requests WHERE request_id=? AND status='Requested'")){
                    s.setString(1,requestId);try(ResultSet rs=s.executeQuery()){if(!rs.next())throw new SQLException("Request is already resolved.");r=row(rs);}
                }
                Long owner=r.clientAccountId!=null?r.clientAccountId:selectedOwner;
                if(owner==null)throw new SQLException("Link the request to an existing client account before approval.");
                BookingDAO.validateClientOwner(c,owner);
                // Legacy payment claims never become paid automatically.
                int id=dao.addBooking(c,new CommercialEvent(-1,r.clientName,r.phone,r.serviceType,r.eventDate,r.notes,total,0,"1. Requirement"),owner);
                try(PreparedStatement st=c.prepareStatement("UPDATE booking_requests SET status='Approved',client_account_id=?,booking_id=? WHERE request_id=? AND status='Requested'")){
                    st.setLong(1,owner);st.setInt(2,id);st.setString(3,requestId);if(st.executeUpdate()!=1)throw new SQLException("Request already resolved.");
                }
                c.commit();return id;
            }catch(Exception ex){c.rollback();throw ex;}
        }
    }
    public static void reject(String id)throws SQLException {
        try(Connection c=DatabaseHelper.connect()){
            ensureSchema(c);try(PreparedStatement s=c.prepareStatement("UPDATE booking_requests SET status='Rejected' WHERE request_id=? AND status='Requested'")){s.setString(1,id);if(s.executeUpdate()!=1)throw new SQLException("Request already resolved.");}
        }
    }
    public static void showAuthorityRequestsDialog(JFrame owner,BookingDAO dao,boolean dark,Runnable onChange){
        JDialog dlg=new JDialog(owner,"Client Booking Requests",true);dlg.setSize(940,490);dlg.setMinimumSize(new Dimension(760,380));dlg.setLocationRelativeTo(owner);
        JPanel root=GlassTheme.backdrop(dark,new BorderLayout(10,10));root.setBorder(BorderFactory.createEmptyBorder(16,16,16,16));
        JLabel heading=new JLabel("Pending Booking Requests");heading.setFont(new Font("SansSerif",Font.BOLD,18));heading.setForeground(GlassTheme.ink(dark));root.add(heading,BorderLayout.NORTH);
        DefaultTableModel model=new DefaultTableModel(new String[]{"Request","Client","Contact","Service","Date","Notes","Budget BDT","Account"},0){public boolean isCellEditable(int r,int c){return false;}};
        JTable table=new JTable(model);GlassTheme.table(table,dark,new int[]{94,125,112,130,100,150,90,104},true);table.setDefaultRenderer(Object.class,GlassTheme.renderer(dark,-1,-1,-1,-1));
        root.add(GlassTheme.premiumTableScroll(table,dark),BorderLayout.CENTER);
        List<PendingRequest> rows=new ArrayList<>();
        Runnable reload=()->{
            try{
                rows.clear();rows.addAll(getPendingRequests());model.setRowCount(0);
                for(PendingRequest r:rows)model.addRow(new Object[]{r.displayId(),r.clientName,r.phone,r.serviceType,r.eventDate,r.notes,r.proposedAmount,r.clientAccountId==null?"Link required":"Linked"});
                heading.setText("Pending Booking Requests ("+rows.size()+")");
            }catch(SQLException ex){GlassDialogs.message(dlg,"Requests unavailable",dark,ex.getMessage(),true);}
        };
        JButton approve=GlassTheme.button("Approve & Add Booking",dark,"primary",false,null),reject=GlassTheme.button("Reject",dark,"danger",false,null),close=GlassTheme.button("Close",dark,"secondary",false,null);
        approve.addActionListener(e->{
            int selected=table.getSelectedRow();if(selected<0){GlassDialogs.message(dlg,"Select a request",dark,"Select a booking request first.",false);return;}
            PendingRequest r=rows.get(table.convertRowIndexToModel(selected));Long linked=r.clientAccountId;
            try{
                JComboBox<BookingDAO.ClientAccount> accounts=new JComboBox<>(dao.listClientAccounts().toArray(BookingDAO.ClientAccount[]::new));GlassTheme.styleCombo(accounts,dark);accounts.setSelectedIndex(-1);
                JTextField budget=new JTextField(String.valueOf(r.proposedAmount>0?r.proposedAmount:15000));
                Object[] fields=linked==null?new Object[]{"Verify the client's identity and select their account:",accounts,"Total booking amount (BDT):",budget,"Previously claimed payments must be verified separately."}:new Object[]{"Total booking amount (BDT):",budget,"Payment starts unpaid until verified."};
                if(!GlassDialogs.confirm(dlg,"Approve Booking",dark,fields))return;
                if(linked==null){BookingDAO.ClientAccount selectedAccount=(BookingDAO.ClientAccount)accounts.getSelectedItem();if(selectedAccount==null)throw new SQLException("Select a verified client account.");linked=selectedAccount.id();}
                approve(dao,r.requestId,linked,Double.parseDouble(budget.getText().trim()));
                reload.run();if(onChange!=null)onChange.run();GlassDialogs.message(dlg,"Booking approved",dark,"Booking added successfully.",false);
            }catch(Exception ex){GlassDialogs.message(dlg,"Cannot approve",dark,ex.getMessage(),true);}
        });
        reject.addActionListener(e->{
            int selected=table.getSelectedRow();if(selected<0)return;
            if(!GlassDialogs.confirm(dlg,"Reject booking request",dark,"Reject this request? The client can see the rejected status."))return;
            try{reject(rows.get(table.convertRowIndexToModel(selected)).requestId);reload.run();if(onChange!=null)onChange.run();}catch(SQLException ex){GlassDialogs.message(dlg,"Cannot reject",dark,ex.getMessage(),true);}
        });
        close.addActionListener(e->dlg.dispose());
        JPanel footer=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));footer.setOpaque(false);footer.add(approve);footer.add(reject);footer.add(close);root.add(footer,BorderLayout.SOUTH);
        dlg.setContentPane(root);reload.run();dlg.setVisible(true);
    }
}
