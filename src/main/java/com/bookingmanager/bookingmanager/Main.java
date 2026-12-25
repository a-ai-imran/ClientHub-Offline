package com.bookingmanager.bookingmanager;

import com.bookingmanager.bookingmanager.database.DatabaseHelper;
import com.bookingmanager.bookingmanager.ui.AuthAndClientPortal;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        DatabaseHelper.initializeDatabase();
        SwingUtilities.invokeLater(AuthAndClientPortal::showLoginWindow);
    }
}