package com.bookingmanager.bookingmanager.database;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseHelper {
    private static final String DB_URL = buildDbUrl();

    private static String buildDbUrl() {
        String userHome = System.getProperty("user.home");
        File appDir = new File(userHome, ".clienthub");
        if (!appDir.exists()) {
            appDir.mkdirs();
        }
        File dbFile = new File(appDir, "booking_data.db");
        return "jdbc:sqlite:" + dbFile.getAbsolutePath();
    }

    public static Connection connect() throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("SQLite JDBC Driver not found!", e);
        }
        Connection connection=DriverManager.getConnection(DB_URL);
        try(Statement statement=connection.createStatement()){
            statement.execute("PRAGMA busy_timeout=5000");
            statement.execute("PRAGMA foreign_keys=ON");
        } catch(SQLException ex){connection.close();throw ex;}
        return connection;
    }

    public static void initializeDatabase() {
        String createBookingsSQL = "CREATE TABLE IF NOT EXISTS bookings ("
                + "booking_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "client_name TEXT NOT NULL,"
                + "phone TEXT NOT NULL,"
                + "event_type TEXT NOT NULL,"
                + "event_date TEXT NOT NULL,"
                + "venue TEXT,"
                + "total_amount REAL NOT NULL,"
                + "paid_amount REAL DEFAULT 0.0,"
                + "delivery_status TEXT DEFAULT 'Pending'"
                + ");";

        String createAccountsSQL = "CREATE TABLE IF NOT EXISTS client_accounts ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "username TEXT NOT NULL UNIQUE,"
                + "password TEXT NOT NULL,"
                + "phone TEXT"
                + ");";

        try (Connection conn = connect(); Statement stmt = conn.createStatement()) {
            stmt.execute(createBookingsSQL);
            stmt.execute(createAccountsSQL);
            System.out.println("Database & Tables initialized successfully at: " + DB_URL);
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
        }
    }
}