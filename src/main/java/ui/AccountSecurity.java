package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.database.BookingDAO;
import com.bookingmanager.bookingmanager.database.DatabaseHelper;
import com.bookingmanager.bookingmanager.database.PasswordSecurity;
import java.sql.*;

/** Role checks for the desktop UI. Initial Authority setup requires a user-chosen password. */
final class AccountSecurity {
    private AccountSecurity() {}

    static String authorityKey(String username) {
        return "auth:" + ("admin".equalsIgnoreCase(username.trim()) ? "admin" : username.trim());
    }

    static boolean needsInitialAuthority() throws SQLException {
        try(Connection c=DatabaseHelper.connect();PreparedStatement s=c.prepareStatement("SELECT 1 FROM client_accounts WHERE LOWER(username) LIKE 'auth:%' LIMIT 1");ResultSet rs=s.executeQuery()){
            return !rs.next();
        }
    }
    /** One-time setup. Store only a hash and private recovery code; no embedded credential. */
    static boolean bootstrapAuthority(String password,String recoveryCode)throws SQLException {
        if(!validNewPassword(password)||recoveryCode==null||recoveryCode.isBlank())return false;
        try(Connection c=DatabaseHelper.connect()){
            c.setAutoCommit(false);
            try(PreparedStatement st=c.prepareStatement("INSERT INTO client_accounts(username,password,phone) SELECT 'auth:admin',?,'' WHERE NOT EXISTS (SELECT 1 FROM client_accounts WHERE LOWER(username) LIKE 'auth:%')")){
                st.setString(1,PasswordSecurity.encode(password));
                if(st.executeUpdate()!=1){c.rollback();return false;}
                PasswordRecovery.replaceCode(c,"auth:admin",recoveryCode);
                c.commit();return true;
            }catch(SQLException|RuntimeException ex){c.rollback();throw ex;}
        }
    }

    static boolean authenticateAuthority(BookingDAO dao, String username, String password) throws SQLException {
        if (username == null || password == null || username.isBlank() || username.contains(":")) return false;
        return dao.authenticateClient(authorityKey(username), password);
    }

    static boolean validNewPassword(String password) {
        if (password == null || password.length() < 8 || !password.equals(password.trim())) return false;
        boolean upper=false, lower=false, digit=false, special=false;
        for (int i=0;i<password.length();i++) {
            char ch=password.charAt(i);
            if (Character.isISOControl(ch)) return false;
            if(ch>='A'&&ch<='Z')upper=true;
            else if(ch>='a'&&ch<='z')lower=true;
            else if(ch>='0'&&ch<='9')digit=true;
            else if(!Character.isWhitespace(ch))special=true;
        }
        return upper&&lower&&digit&&special;
    }

    static boolean registerAuthority(String operator, String operatorPassword, String username, String password, String phone) throws SQLException {
        BookingDAO dao = new BookingDAO();
        if (!authenticateAuthority(dao, operator, operatorPassword)
                || username == null || username.isBlank() || username.contains(":") || "admin".equalsIgnoreCase(username.trim())
                || !Character.isLetter(username.trim().charAt(0)) || username.codePoints().anyMatch(Character::isWhitespace)
                || !validNewPassword(password)) return false;
        String name = username.trim();
        if (dao.isUsernameTaken(name) || dao.isUsernameTaken("auth:" + name)) return false;
        return dao.registerClient("auth:" + name, password, phone);
    }

    /** Change the signed-in Authority password and rotate the recovery code atomically. */
    static boolean changeAuthorityPassword(String username,String current,String next,String recoveryCode)throws SQLException {
        if(username==null||username.isBlank()||username.contains(":")||current==null
                ||!validNewPassword(next)||next.equals(current.trim())||recoveryCode==null||recoveryCode.isBlank())return false;
        String key=authorityKey(username);
        try(Connection conn=DatabaseHelper.connect()){
            conn.setAutoCommit(false);
            try {
                String prior=null;
                try(PreparedStatement st=conn.prepareStatement("SELECT password FROM client_accounts WHERE username=?")){
                    st.setString(1,key);
                    try(ResultSet rs=st.executeQuery()){if(rs.next())prior=rs.getString(1);}
                }
                if(prior==null||!PasswordSecurity.matches(current.trim(),prior)){conn.rollback();return false;}
                try(PreparedStatement st=conn.prepareStatement("UPDATE client_accounts SET password=? WHERE username=? AND password=?")){
                    st.setString(1,PasswordSecurity.encode(next));st.setString(2,key);st.setString(3,prior);
                    if(st.executeUpdate()!=1){conn.rollback();return false;}
                }
                PasswordRecovery.replaceCode(conn,key,recoveryCode);
                conn.commit();
                return true;
            }catch(SQLException|RuntimeException ex){conn.rollback();throw ex;}
        }
    }
}
