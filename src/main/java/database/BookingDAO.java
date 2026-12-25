package com.bookingmanager.bookingmanager.database;

import com.bookingmanager.bookingmanager.exceptions.DoubleBookingException;
import com.bookingmanager.bookingmanager.exceptions.InvalidAmountException;
import model.CommercialEvent;
import com.bookingmanager.bookingmanager.model.Event;
import com.bookingmanager.bookingmanager.model.WeddingEvent;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Local SQLite booking access. Client views must query by authenticated account id. */
public class BookingDAO {
    public record ClientAccount(long id,String username,String phone) {
        @Override public String toString(){return username+(phone==null||phone.isBlank()?"":" · "+phone);}
    }
    public BookingDAO() {
        DatabaseHelper.initializeDatabase();
        try(Connection c=DatabaseHelper.connect()){ensureOwnership(c);}
        catch(SQLException ex){throw new IllegalStateException("Cannot initialize booking storage",ex);}
    }
    private static synchronized void ensureOwnership(Connection c)throws SQLException {
        boolean hasOwner=false;
        try(Statement st=c.createStatement();ResultSet rs=st.executeQuery("PRAGMA table_info(bookings)")){
            while(rs.next())if("client_account_id".equalsIgnoreCase(rs.getString("name")))hasOwner=true;
        }
        try(Statement st=c.createStatement()){
            if(!hasOwner)st.executeUpdate("ALTER TABLE bookings ADD COLUMN client_account_id INTEGER REFERENCES client_accounts(id)");
            st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_booking_owner ON bookings(client_account_id)");
            // Existing records remain untouched; prevent new conflicting inserts/date changes.
            st.executeUpdate("CREATE TRIGGER IF NOT EXISTS booking_date_insert_guard BEFORE INSERT ON bookings WHEN EXISTS (SELECT 1 FROM bookings WHERE event_date=NEW.event_date) BEGIN SELECT RAISE(ABORT,'Date conflict'); END");
            st.executeUpdate("CREATE TRIGGER IF NOT EXISTS booking_date_update_guard BEFORE UPDATE OF event_date ON bookings WHEN NEW.event_date<>OLD.event_date AND EXISTS (SELECT 1 FROM bookings WHERE event_date=NEW.event_date AND booking_id<>OLD.booking_id) BEGIN SELECT RAISE(ABORT,'Date conflict'); END");
        }
    }

    public boolean registerClient(String username,String password,String phone)throws SQLException {
        String user=username==null?"":username.trim(), pass=password==null?"":password.trim();
        if(user.isBlank()||pass.isBlank())throw new SQLException("Username and password are required.");
        if(isUsernameTaken(user))return false;
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("INSERT INTO client_accounts(username,password,phone) VALUES(?,?,?)")){
            st.setString(1,user);st.setString(2,PasswordSecurity.encode(pass));st.setString(3,phone==null?"":phone.trim());
            return st.executeUpdate()==1;
        }
    }
    public boolean authenticateClient(String username,String password)throws SQLException {
        String user=username==null?"":username.trim(), pass=password==null?"":password.trim();
        String stored;
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("SELECT password FROM client_accounts WHERE username=?")){
            st.setString(1,user);
            try(ResultSet rs=st.executeQuery()){if(!rs.next())return false;stored=rs.getString(1);}
            if(!PasswordSecurity.matches(pass,stored))return false;
            if(!PasswordSecurity.isEncoded(stored))try(PreparedStatement update=c.prepareStatement("UPDATE client_accounts SET password=? WHERE username=? AND password=?")){
                update.setString(1,PasswordSecurity.encode(pass));update.setString(2,user);update.setString(3,stored);
                if(update.executeUpdate()!=1)return false;
            }
            return true;
        }
    }
    public boolean isUsernameTaken(String username)throws SQLException {
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("SELECT 1 FROM client_accounts WHERE LOWER(username)=LOWER(?)")){
            st.setString(1,username==null?"":username.trim());try(ResultSet rs=st.executeQuery()){return rs.next();}
        }
    }

    public ClientAccount findClientAccount(String username)throws SQLException {
        if(username==null||username.isBlank()||username.toLowerCase(java.util.Locale.ROOT).startsWith("auth:"))return null;
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("SELECT id,username,phone FROM client_accounts WHERE username=? AND LOWER(username) NOT LIKE 'auth:%'")){
            st.setString(1,username.trim());try(ResultSet rs=st.executeQuery()){return rs.next()?new ClientAccount(rs.getLong(1),rs.getString(2),rs.getString(3)):null;}
        }
    }
    public List<ClientAccount> listClientAccounts()throws SQLException {
        List<ClientAccount> list=new ArrayList<>();
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("SELECT id,username,phone FROM client_accounts WHERE LOWER(username) NOT LIKE 'auth:%' ORDER BY username COLLATE NOCASE");ResultSet rs=st.executeQuery()){
            while(rs.next())list.add(new ClientAccount(rs.getLong(1),rs.getString(2),rs.getString(3)));
        }
        return list;
    }
    public Long getBookingOwner(int bookingId)throws SQLException {
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("SELECT client_account_id FROM bookings WHERE booking_id=?")){
            st.setInt(1,bookingId);try(ResultSet rs=st.executeQuery()){if(!rs.next())throw new SQLException("Booking not found.");long owner=rs.getLong(1);return rs.wasNull()?null:owner;}
        }
    }
    public static void validateClientOwner(Connection c,Long accountId)throws SQLException {
        if(accountId==null)return;
        try(PreparedStatement st=c.prepareStatement("SELECT 1 FROM client_accounts WHERE id=? AND LOWER(username) NOT LIKE 'auth:%'")){
            st.setLong(1,accountId);try(ResultSet rs=st.executeQuery()){if(!rs.next())throw new SQLException("Select an existing Client account.");}
        }
    }
    public static void validateBooking(Event event)throws InvalidAmountException {
        double total=event.getTotalAmount(),paid=event.getPaidAmount();
        if(!Double.isFinite(total)||!Double.isFinite(paid)||total<=0||paid<0||paid>total)throw new InvalidAmountException("Enter valid finite amounts. Paid cannot exceed total.");
        if(event.getClientName()==null||event.getClientName().isBlank()||event.getPhone()==null||event.getPhone().isBlank()||event.getEventType()==null||event.getEventType().isBlank())throw new InvalidAmountException("Client name, contact and service are required.");
        try{if(!LocalDate.parse(event.getEventDate()).toString().equals(event.getEventDate()))throw new IllegalArgumentException();}
        catch(Exception ex){throw new InvalidAmountException("Enter a real date in YYYY-MM-DD format.");}
    }
    public void addBooking(Event event)throws SQLException,DoubleBookingException,InvalidAmountException {addBooking(event,null);}
    public int addBooking(Event event,Long accountId)throws SQLException,DoubleBookingException,InvalidAmountException {
        try(Connection c=DatabaseHelper.connect()){return addBooking(c,event,accountId);}
    }
    /** Caller may use an existing transaction, e.g. approving a booking request. */
    public int addBooking(Connection c,Event event,Long accountId)throws SQLException,DoubleBookingException,InvalidAmountException {
        validateBooking(event);validateClientOwner(c,accountId);
        if(isDateBooked(c,event.getEventDate(),-1))throw new DoubleBookingException("Date conflict! Already booked on "+event.getEventDate());
        String sql="INSERT INTO bookings(client_name,phone,event_type,event_date,venue,total_amount,paid_amount,delivery_status,client_account_id) VALUES(?,?,?,?,?,?,?,?,?)";
        try(PreparedStatement st=c.prepareStatement(sql)){
            bindEvent(st,event);bindOwner(st,9,accountId);st.executeUpdate();
            try(Statement last=c.createStatement();ResultSet rs=last.executeQuery("SELECT last_insert_rowid()")){if(rs.next())return rs.getInt(1);}
            throw new SQLException("Could not determine new booking id.");
        }catch(SQLException ex){if(ex.getMessage()!=null&&ex.getMessage().toLowerCase(java.util.Locale.ROOT).contains("date conflict"))throw new DoubleBookingException("Date conflict! Already booked on "+event.getEventDate());throw ex;}
    }
    private static void bindEvent(PreparedStatement st,Event e)throws SQLException {
        st.setString(1,e.getClientName());st.setString(2,e.getPhone());st.setString(3,e.getEventType());st.setString(4,e.getEventDate());st.setString(5,e.getVenue());st.setDouble(6,e.getTotalAmount());st.setDouble(7,e.getPaidAmount());st.setString(8,e.getDeliveryStatus());
    }
    private static void bindOwner(PreparedStatement st,int i,Long owner)throws SQLException {if(owner==null)st.setNull(i,Types.INTEGER);else st.setLong(i,owner);}
    private static Event fromRow(ResultSet rs)throws SQLException {
        int id=rs.getInt("booking_id");String name=rs.getString("client_name"),phone=rs.getString("phone"),type=rs.getString("event_type"),date=rs.getString("event_date"),venue=rs.getString("venue"),status=rs.getString("delivery_status");
        double total=rs.getDouble("total_amount"),paid=rs.getDouble("paid_amount");
        return "Wedding".equalsIgnoreCase(type)?new WeddingEvent(id,name,phone,date,venue,total,paid,status):new CommercialEvent(id,name,phone,type,date,venue,total,paid,status);
    }
    public List<Event> getAllBookings()throws SQLException {
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("SELECT * FROM bookings ORDER BY event_date,booking_id");ResultSet rs=st.executeQuery()){
            List<Event> rows=new ArrayList<>();while(rs.next())rows.add(fromRow(rs));return rows;
        }
    }
    public List<Event> getBookingsForClient(long accountId)throws SQLException {
        if(accountId<=0)return List.of();
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("SELECT b.* FROM bookings b JOIN client_accounts a ON a.id=b.client_account_id WHERE a.id=? AND LOWER(a.username) NOT LIKE 'auth:%' ORDER BY b.event_date,b.booking_id")){
            st.setLong(1,accountId);try(ResultSet rs=st.executeQuery()){List<Event> rows=new ArrayList<>();while(rs.next())rows.add(fromRow(rs));return rows;}
        }
    }
    public Event getBookingForClient(long accountId,int id)throws SQLException {
        if(accountId<=0)return null;
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("SELECT b.* FROM bookings b JOIN client_accounts a ON a.id=b.client_account_id WHERE a.id=? AND b.booking_id=? AND LOWER(a.username) NOT LIKE 'auth:%'")){
            st.setLong(1,accountId);st.setInt(2,id);try(ResultSet rs=st.executeQuery()){return rs.next()?fromRow(rs):null;}
        }
    }
    public void updateBooking(Event event)throws SQLException,DoubleBookingException,InvalidAmountException {updateBookingInternal(event,null,false);}
    public void updateBooking(Event event,Long accountId)throws SQLException,DoubleBookingException,InvalidAmountException {updateBookingInternal(event,accountId,true);}
    private void updateBookingInternal(Event e,Long owner,boolean changeOwner)throws SQLException,DoubleBookingException,InvalidAmountException {
        validateBooking(e);
        try(Connection c=DatabaseHelper.connect()){
            if(changeOwner)validateClientOwner(c,owner);
            String oldDate;
            try(PreparedStatement q=c.prepareStatement("SELECT event_date FROM bookings WHERE booking_id=?")){
                q.setInt(1,e.getBookingId());try(ResultSet rs=q.executeQuery()){if(!rs.next())throw new SQLException("Booking no longer exists.");oldDate=rs.getString(1);}
            }
            if(!e.getEventDate().equals(oldDate)&&isDateBooked(c,e.getEventDate(),e.getBookingId()))throw new DoubleBookingException("Date conflict! Already booked on "+e.getEventDate());
            String sql="UPDATE bookings SET client_name=?,phone=?,event_type=?,event_date=?,venue=?,total_amount=?,paid_amount=?,delivery_status=?"+(changeOwner?",client_account_id=?":"")+" WHERE booking_id=?";
            try(PreparedStatement st=c.prepareStatement(sql)){
                bindEvent(st,e);if(changeOwner)bindOwner(st,9,owner);st.setInt(changeOwner?10:9,e.getBookingId());
                if(st.executeUpdate()!=1)throw new SQLException("Booking no longer exists.");
            }
        }
    }
    public void recordVerifiedPayment(int bookingId,double amount)throws SQLException {
        if(!Double.isFinite(amount)||amount<=0)throw new SQLException("Enter a positive amount.");
        try{java.math.BigDecimal.valueOf(amount).setScale(2,java.math.RoundingMode.UNNECESSARY);}catch(ArithmeticException ex){throw new SQLException("Use up to two decimal places.");}
        try(Connection c=DatabaseHelper.connect()){
            boolean hasRequests;
            try(PreparedStatement q=c.prepareStatement("SELECT 1 FROM sqlite_master WHERE type='table' AND name='payment_requests'");ResultSet rs=q.executeQuery()){hasRequests=rs.next();}
            String guard=hasRequests?" AND NOT EXISTS (SELECT 1 FROM payment_requests p WHERE p.booking_id=bookings.booking_id AND p.status='Pending')":"";
            try(PreparedStatement st=c.prepareStatement("UPDATE bookings SET paid_amount=ROUND(paid_amount+?,2) WHERE booking_id=? AND paid_amount>=0 AND paid_amount+?<=total_amount+0.0000001"+guard)){
                st.setDouble(1,amount);st.setInt(2,bookingId);st.setDouble(3,amount);
                if(st.executeUpdate()!=1)throw new SQLException("Amount exceeds the current due or a payment claim is pending.");
            }
        }
    }
    public void deleteBooking(int bookingId)throws SQLException {
        try(Connection c=DatabaseHelper.connect();PreparedStatement st=c.prepareStatement("DELETE FROM bookings WHERE booking_id=?")){st.setInt(1,bookingId);st.executeUpdate();}
    }
    public boolean isDateAvailable(String date,int ignoreBookingId)throws SQLException {
        try{LocalDate.parse(date);}catch(Exception ex){return false;}
        try(Connection c=DatabaseHelper.connect()){return !isDateBooked(c,date,ignoreBookingId);}
    }
    private boolean isDateBooked(Connection c,String date,int ignoreBookingId)throws SQLException {
        try(PreparedStatement st=c.prepareStatement("SELECT 1 FROM bookings WHERE event_date=? AND booking_id<>? LIMIT 1")){
            st.setString(1,date);st.setInt(2,ignoreBookingId);try(ResultSet rs=st.executeQuery()){return rs.next();}
        }
    }
}
