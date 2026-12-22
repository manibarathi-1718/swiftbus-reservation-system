# Bus Reservation System

A bus ticket booking and fleet management project built with **Core Java**, **JDBC + MySQL**, and a responsive **HTML, CSS, and JavaScript** web interface.

---

## Key Features

- **Admin & User Login**:
  - Role-based login and new user registration (`SHA-256` password hashing in Java).
  - **Users** can search seats by date, book tickets, view their bookings, and cancel their own bookings.
  - **Admins** can add new buses, view all bookings, cancel any booking, and view registered accounts.
- **Bus & Route Details**: Stores Bus No, AC/Non-AC type, Seat Capacity, Driver Name, Origin (`From`), Destination (`To`), Journey Duration, and Ticket Fare (`Rs.`).
- **Route Search & Interactive Seat Selection**: Filter buses by `From → To` route and view date-wise 2+2 seat layout showing available (`[NN]`) vs booked (`[XX]`) seats.
- **Printable Ticket Receipt**: Print or save a clean e-ticket directly from the booking confirmation modal or bookings table.
- **Passenger Management**: Dedicated `Passenger` model capturing Name, Age, Gender, Phone, and Email with validation.
- **Unique Booking Numbers & Cancellation**: Generates booking IDs (e.g., `BK1001`) and frees seats automatically upon cancellation.
- **Confirmation Email Receipts**: Generates booking and cancellation confirmation emails (archived under `data/emails/` in Java and shown in a modal/inbox on the web app).
- **Database Persistence (DAO Pattern)**:
  - Connects to **MySQL** via JDBC (`BusDAO`, `BookingDAO`, `AuthService`, `DBConnection`) when `db.properties` and the MySQL Connector JAR are present.
  - Automatically falls back to local file storage (`data/*.db`) when MySQL is not configured.
- **Responsive Web App (`web/`)**: Works on desktop, tablet, and mobile browsers with `localStorage` persistence.

---

## Tech Stack

- **Backend / Console App**: Java (JDK 24), JDBC, DAO Pattern
- **Database**: MySQL 8.0 (with local file DB fallback)
- **Frontend**: HTML5, CSS3, Vanilla JavaScript

---

## Project Structure

```text
bus reservation system/
├── busdemo.java              # Main console application & role-based menus
├── WebServer.java            # Built-in Java HTTP server & REST API for MySQL web sync
├── bus.java                  # Bus model (number, AC, capacity, driver, route, duration)
├── Passenger.java            # Passenger model & input validation
├── Booking.java              # Booking model (booking number, seat, date, owner)
├── User.java                 # User/Admin account model
├── AuthService.java          # Login, registration & SHA-256 hashing
├── BusDAO.java               # Bus database operations
├── BookingDAO.java           # Booking & seat availability database operations
├── DBConnection.java         # MySQL JDBC & local file DB connection manager
├── EmailService.java         # Confirmation & cancellation email generator
├── schema.sql                # MySQL database, tables & sample seed data
├── db.properties.example     # Template for MySQL credentials (copy to db.properties)
└── web/
    ├── index.html            # Responsive web application UI
    ├── styles.css            # Desktop & mobile styling
    └── app.js                # Booking, seat map, auth & email logic
```

---

## Demo Accounts

| Role | Username | Password |
|------|----------|----------|
| **Admin** | `admin` | `admin123` |
| **User** | `user` | `user123` |

---

## How to Run

### 1. Run the Website Connected to MySQL (Full-Stack Mode)
```powershell
javac *.java
java -cp ".;mysql-connector-j-26.10.0.jar" WebServer
```
Then open `http://localhost:8080` in Chrome or Edge. All web logins, bookings, cancellations, and added buses save directly into MySQL.

### 2. Run the Website Standalone (No Server Needed)
Open `web/index.html` directly in Chrome or Edge, or run in PowerShell:
```powershell
Start-Process "web\index.html"
```

### 3. Run the Java Console App (Local File DB Mode)
```powershell
javac *.java
java busdemo
```

### 4. Run the Java Console App with MySQL
1. Run `schema.sql` in **MySQL Workbench** to create the `bus_reservation` database and tables.
2. Copy `db.properties.example` to `db.properties` and enter your MySQL password:
   ```properties
   db.url=jdbc:mysql://localhost:3306/bus_reservation
   db.user=root
   db.password=YOUR_MYSQL_PASSWORD
   ```
3. Place `mysql-connector-j-*.jar` in the project root and run:
   ```powershell
   javac *.java
   java -cp ".;mysql-connector-j-26.10.0.jar" busdemo
   ```

---

## Useful MySQL Queries

```sql
USE bus_reservation;
SELECT * FROM buses;
SELECT * FROM bookings;
SELECT username, role, full_name, email FROM users;
```
