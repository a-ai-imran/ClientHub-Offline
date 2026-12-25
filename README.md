# ClientHub — Offline

**Cross-platform booking and client management system — v1.1**

An offline Java desktop application designed for photography, event management and service-based businesses. Developed as an Advanced Programming (Java) project.

**Course Supervisor:** [M. A. Nur Quraishi](https://mail.bubt.edu.bd/department/department-of-computer-science-engineering/faculty/profile/MANQ), Lecturer, Department of CSE, BUBT.

## Interface Preview

Compiled Swing UI previews with fictional sample data (not a hosted web demo).

| Light mode | Dark mode |
| --- | --- |
| ![Authority Dashboard — light](ClientHub_Authority_Light.png) | ![Authority Dashboard — dark](ClientHub_Authority_Dark.png) |
| Authority Dashboard | Authority Dashboard |
| ![Client Portal — light](ClientHub_Client_Light.png) | ![Client Portal — dark](ClientHub_Client_Dark.png) |
| Client Portal | Client Portal |
| ![Login — light](ClientHub_Login_Light.png) | ![Login — dark](ClientHub_Login_Dark.png) |
| Login | Login |

## Features

### Authority dashboard
- Manage bookings, client details, milestones and paid/due balances.
- Review booking requests and manually approve or reject payment claims.
- Calendar with booking-date availability, deadline notifications and search/filter.
- Monthly booked value by event date, with paid/due breakdown.
- Generate PDF invoices, export CSV and back up/restore local SQLite data.
- Manage Authority accounts and recover client passwords.

### Client portal
- Create a client account, sign in, manage a local profile and request a password reset.
- View only bookings linked to the authenticated client account.
- Select a free calendar date and request a booking.
- Submit payment claims for Authority verification and download confirmed booking invoices.

### Interface
- Java Swing with FlatLaf; custom glass-style UI, light/dark modes and responsive tables.
- Smooth turquoise hover animations and static focused-input borders.
- Booking date picker and consistent glass-style dialogs.

## Technology

| Component | Technology |
| --- | --- |
| Language | Java 21 |
| Desktop UI | Java Swing, FlatLaf |
| Data | SQLite via JDBC |
| Documents | OpenPDF |
| Build | Maven |

## Getting started

Install **JDK 21** and Maven, or use the included Maven Wrapper.

Windows:
```powershell
.\mvnw.cmd clean package
java -jar target\BookingManager-1.1.0.jar
```

macOS / Linux:
```bash
./mvnw clean package
java -jar target/BookingManager-1.1.0.jar
```

Alternatively, open the folder in IntelliJ IDEA as a Maven project and run `com.bookingmanager.bookingmanager.Main`.

The application creates its own local database in `~/.clienthub/`. No existing customer database is included in this repository. On first launch, select Authority and choose Login to create the initial admin account with your own strong password and save the private recovery code. There is no built-in login password. Use **My Profile → Manage Authority** to manage Authority accounts or change your password. Legacy password values upgrade to salted PBKDF2 hashes on successful login; new passwords are hashed when saved.

## Architecture

The project separates the Swing UI, SQLite data access, event models, validation exceptions, notifications and invoice exporting. Database queries use prepared statements. Client ownership and payment updates use account and booking IDs.

## Important limitations

- This is a **local desktop application**, not an internet-hosted booking service. Both roles operate on one installation/database.
