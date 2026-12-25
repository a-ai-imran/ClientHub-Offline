package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.database.DatabaseHelper;
import com.bookingmanager.bookingmanager.database.PasswordSecurity;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.*;
import java.util.Base64;

/** Offline, single-use recovery keys for registered accounts. */
final class PasswordRecovery {
    private PasswordRecovery() {}
    private static final SecureRandom RANDOM = new SecureRandom();

    static String newCode() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String code) {
        try {
            return Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void ensureTable(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS account_recovery ("
                    + "account_id INTEGER PRIMARY KEY, code_hash TEXT NOT NULL, "
                    + "FOREIGN KEY(account_id) REFERENCES client_accounts(id) ON DELETE CASCADE)");
        }
    }

    static boolean hasCode(String username) throws SQLException {
        try (Connection conn = DatabaseHelper.connect()) {
            ensureTable(conn);
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT 1 FROM account_recovery r JOIN client_accounts a ON a.id=r.account_id WHERE a.username=?")) {
                stmt.setString(1, username);
                try (ResultSet rs = stmt.executeQuery()) { return rs.next(); }
            }
        }
    }

    // Called only after the original password has been authenticated.
    static boolean saveCode(String username, String code) throws SQLException {
        try (Connection conn = DatabaseHelper.connect()) {
            ensureTable(conn);
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT OR IGNORE INTO account_recovery(account_id,code_hash) "
                            + "SELECT id,? FROM client_accounts WHERE username=?")) {
                stmt.setString(1, hash(code));
                stmt.setString(2, username);
                return stmt.executeUpdate() == 1;
            }
        }
    }

    /** Called inside the Authority password-change transaction to revoke the old code. */
    static void replaceCode(Connection conn, String username,String code) throws SQLException {
        ensureTable(conn);
        try(PreparedStatement st=conn.prepareStatement(
                "INSERT INTO account_recovery(account_id,code_hash) SELECT id,? FROM client_accounts WHERE username=? "
                +"ON CONFLICT(account_id) DO UPDATE SET code_hash=excluded.code_hash")){
            st.setString(1,hash(code));st.setString(2,username);
            if(st.executeUpdate()!=1)throw new SQLException("Recovery account unavailable");
        }
    }

    static boolean reset(String username, String code, String newPassword) throws SQLException {
        if (username == null || code == null || code.isBlank() || !AccountSecurity.validNewPassword(newPassword)) return false;
        try (Connection conn = DatabaseHelper.connect()) {
            ensureTable(conn);
            conn.setAutoCommit(false);
            try (PreparedStatement consume = conn.prepareStatement(
                    "DELETE FROM account_recovery WHERE code_hash=? AND account_id="
                            + "(SELECT id FROM client_accounts WHERE username=?)");
                 PreparedStatement update = conn.prepareStatement(
                         "UPDATE client_accounts SET password=? WHERE username=?")) {
                consume.setString(1, hash(code));
                consume.setString(2, username);
                if (consume.executeUpdate() != 1) {
                    conn.rollback();
                    return false;
                }
                update.setString(1, PasswordSecurity.encode(newPassword));
                update.setString(2, username);
                if (update.executeUpdate() != 1) {
                    conn.rollback();
                    return false;
                }
                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }
}
