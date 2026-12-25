package com.bookingmanager.bookingmanager.ui;

import com.bookingmanager.bookingmanager.database.DatabaseHelper;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteConnection;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.IOException;
import java.nio.file.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Authority-only UI for a consistent, local SQLite snapshot and restore. */
final class DatabaseBackupDialog {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final String[] BOOKINGS = {"booking_id","client_name","phone","event_type","event_date","venue","total_amount","paid_amount","delivery_status"};
    private static final String[] ACCOUNTS = {"id","username","password","phone"};

    private DatabaseBackupDialog() {}

    static void show(JFrame owner, boolean dark, Runnable afterRestore) {
        JLabel details = new JLabel("<html><b>Database Backup &amp; Restore</b><br><br>"
                + "Create a private copy of bookings, accounts and saved request/payment records.<br>"
                + "Restore replaces database records with the selected snapshot.<br>"
                + "Profile photos, legacy external request files and exported PDFs are not included.<br>"
                + "Keep backups private; they may contain personal and login data.</html>");
        details.setFont(new Font("SansSerif", Font.PLAIN, 12));
        details.setForeground(GlassTheme.ink(dark));
        Object[] options = {"Create Backup", "Restore Backup", "Cancel"};
        int action=GlassDialogs.choose(owner,"Database Backup & Restore",dark,new Object[]{details},new String[]{"Create Backup","Restore Backup","Cancel"},0);
        if (action != 0 && action != 1) return;

        JFileChooser chooser = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("ClientHub SQLite database (*.db, *.sqlite, *.sqlite3)", "db", "sqlite", "sqlite3"));
        if (action == 0) {
            chooser.setDialogTitle("Save a private database backup");
            chooser.setSelectedFile(new java.io.File("ClientHub-backup-" + timestamp() + ".db"));
            if (chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION) return;
            Path target = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
            if (!target.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".db")
                    && !target.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".sqlite")
                    && !target.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".sqlite3")) {
                target = target.resolveSibling(target.getFileName() + ".db");
            }
            if (Files.exists(target)) {
                GlassDialogs.message(owner,"Backup",dark,"Choose a new filename. Existing backups will not be overwritten.",true);
                return;
            }
            Path chosen = target;
            runTask(owner,dark, "Creating database backup…", () -> createBackup(chosen), result ->
                    GlassDialogs.message(owner,"Backup complete",dark,"Backup saved successfully:\n"+result+"\n\nKeep this file private.",false));
        } else {
            chooser.setDialogTitle("Select your own ClientHub database backup");
            if (chooser.showOpenDialog(owner) != JFileChooser.APPROVE_OPTION) return;
            Path source = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
            if(!GlassDialogs.confirm(owner,"Confirm Database Restore",dark,"Restore Backup",new Object[]{
                    "Restore selected backup?",source.toString(),
                    "This replaces current SQLite bookings, accounts and saved requests/payments, including passwords.",
                    "A safety copy of the current database will be created first.",
                    "Close any other running ClientHub instances before continuing. You will sign in again."}))return;
            runTask(owner,dark, "Checking and restoring database…", () -> restoreBackup(source), result -> {
                GlassDialogs.message(owner,"Restore complete",dark,"Database restored successfully.\nPrevious database saved at:\n"+result+"\n\nPlease sign in again.",false);
                afterRestore.run();
            });
        }
    }

    private static <T> void runTask(JFrame owner, boolean dark,String message, Callable<T> task, Consumer<T> success) {
        JDialog progress = new JDialog(owner, "Please wait", true);
        progress.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JPanel panel=GlassDialogs.content(dark,new BorderLayout(0,12),18,22,18,22);
        panel.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        panel.add(new JLabel(message), BorderLayout.NORTH);
        JProgressBar bar = new JProgressBar();
        bar.setIndeterminate(true);
        panel.add(bar, BorderLayout.CENTER);
        progress.setContentPane(panel);
        progress.setSize(330, 115);
        progress.setLocationRelativeTo(owner);
        new SwingWorker<T, Void>() {
            protected T doInBackground() throws Exception { return task.call(); }
            protected void done() {
                progress.dispose();
                try { success.accept(get()); }
                catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    GlassDialogs.message(owner,"Database operation failed",dark,cause.getMessage(),true);
                }
            }
        }.execute();
        progress.setVisible(true);
    }

    private static String timestamp() { return LocalDateTime.now().format(STAMP); }

    static Path createBackup(Path requested) throws IOException, SQLException {
        Path target = requested.toAbsolutePath().normalize();
        try (Connection live = DatabaseHelper.connect()) {
            Path livePath = databasePath(live);
            checkNotLive(target, livePath);
            return writeSnapshot(live, target);
        }
    }

    static Path restoreBackup(Path requested) throws IOException, SQLException {
        Path source = requested.toAbsolutePath().normalize();
        if (!Files.isRegularFile(source) || Files.size(source) == 0)
            throw new IOException("No valid backup file was selected.");
        try (Connection live = DatabaseHelper.connect()) {
            Path livePath = databasePath(live);
            checkNotLive(source, livePath);
            Path backupDir = livePath.getParent().resolve("backups");
            Files.createDirectories(backupDir);
            Path staging = Files.createTempFile(backupDir, ".restore-", ".db");
            Path previous = backupDir.resolve("before-restore-" + timestamp() + ".db");
            try {
                // Snapshot the selected file to a private staging database, then validate
                // before touching the live database. This also handles source WAL pages.
                try (Connection input = readOnly(source)) {
                    validate(input);
                    sqliteBackup(input, staging);
                }
                try (Connection staged = readOnly(staging)) { validate(staged); }
                writeSnapshot(live, previous);

                boolean attempted = false;
                try {
                    attempted = true;
                    sqliteRestore(live, staging);
                    validate(live);
                    return previous;
                } catch (SQLException restoreError) {
                    if (attempted) {
                        try { sqliteRestore(live, previous); validate(live); }
                        catch (SQLException recoveryError) {
                            restoreError.addSuppressed(recoveryError);
                            throw new SQLException("Restore failed and automatic rollback could not be verified. Close the app. Safety copy: "
                                    + previous, restoreError);
                        }
                    }
                    throw new SQLException("Restore failed. Original database restored from safety copy:\n" + previous,
                            restoreError);
                }
            } finally {
                Files.deleteIfExists(staging);
            }
        }
    }

    private static Path databasePath(Connection connection) throws SQLException, IOException {
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA database_list")) {
            while (rs.next()) {
                if ("main".equals(rs.getString("name"))) {
                    String file = rs.getString("file");
                    if (file == null || file.isBlank()) break;
                    return Path.of(file).toRealPath();
                }
            }
        }
        throw new SQLException("The live ClientHub database path is unavailable.");
    }

    private static void checkNotLive(Path choice, Path live) throws IOException {
        Path normal = choice.toAbsolutePath().normalize();
        if (normal.equals(live) || (Files.exists(normal) && Files.isSameFile(normal, live))
                || normal.equals(Path.of(live + "-wal")) || normal.equals(Path.of(live + "-shm"))
                || normal.equals(Path.of(live + "-journal")))
            throw new IOException("Choose a different file, not the active database.");
    }

    private static Connection readOnly(Path file) throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.setReadOnly(true);
        return DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath(), config.toProperties());
    }

    private static void sqliteBackup(Connection from, Path destination) throws SQLException {
        int result = from.unwrap(SQLiteConnection.class).getDatabase()
                .backup("main", destination.toAbsolutePath().toString(), null);
        if (result != 0) throw new SQLException("SQLite backup did not finish (code " + result + ").");
    }

    private static void sqliteRestore(Connection to, Path source) throws SQLException {
        int result = to.unwrap(SQLiteConnection.class).getDatabase()
                .restore("main", source.toAbsolutePath().toString(), null);
        if (result != 0) throw new SQLException("SQLite restore did not finish (code " + result + ").");
    }

    private static Path writeSnapshot(Connection from, Path target) throws IOException, SQLException {
        if (Files.exists(target)) throw new FileAlreadyExistsException(target.toString());
        Path parent = target.getParent();
        if (parent == null || !Files.isDirectory(parent)) throw new IOException("Choose an existing folder.");
        Path temp = Files.createTempFile(parent, ".clienthub-backup-", ".db");
        try {
            sqliteBackup(from, temp);
            try (Connection copy = readOnly(temp)) { validate(copy); }
            Files.move(temp, target); // Never overwrite another backup.
            return target;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void validate(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA integrity_check")) {
            if (!rs.next() || !"ok".equalsIgnoreCase(rs.getString(1)) || rs.next())
                throw new SQLException("The SQLite backup failed its integrity check.");
        }
        checkTable(conn, "bookings", BOOKINGS);
        checkTable(conn, "client_accounts", ACCOUNTS);
    }

    private static void checkTable(Connection conn, String table, String[] columns) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT type FROM sqlite_master WHERE name=? AND type='table'")) {
            stmt.setString(1, table);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) throw new SQLException("This is not a compatible ClientHub database: missing " + table);
            }
        }
        Set<String> names = new HashSet<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) names.add(rs.getString("name"));
        }
        for (String column : columns) {
            if (!names.contains(column))
                throw new SQLException("This is not a compatible ClientHub database: missing " + table + "." + column);
        }
    }
}
