CREATE DATABASE IF NOT EXISTS bus_reservation;
USE bus_reservation;

CREATE TABLE IF NOT EXISTS buses (
    bus_no INT PRIMARY KEY,
    ac BOOLEAN NOT NULL,
    capacity INT NOT NULL,
    driver_name VARCHAR(100) NOT NULL,
    from_location VARCHAR(100) NOT NULL,
    to_location VARCHAR(100) NOT NULL,
    duration VARCHAR(50) NOT NULL,
    fare INT NOT NULL DEFAULT 500
);

CREATE TABLE IF NOT EXISTS users (
    username VARCHAR(50) PRIMARY KEY,
    password_hash VARCHAR(64) NOT NULL,
    role VARCHAR(20) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    email VARCHAR(120) NOT NULL
);

CREATE TABLE IF NOT EXISTS bookings (
    booking_number VARCHAR(20) PRIMARY KEY,
    bus_no INT NOT NULL,
    seat_no INT NOT NULL,
    travel_date DATE NOT NULL,
    passenger_name VARCHAR(100) NOT NULL,
    passenger_age INT NOT NULL,
    passenger_gender VARCHAR(20) NOT NULL,
    passenger_phone VARCHAR(20) NOT NULL,
    passenger_email VARCHAR(120) NOT NULL,
    booked_by VARCHAR(50) NOT NULL DEFAULT 'guest',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY unique_bus_date_seat (bus_no, travel_date, seat_no),
    CONSTRAINT fk_booking_bus FOREIGN KEY (bus_no) REFERENCES buses(bus_no) ON DELETE CASCADE
);

INSERT IGNORE INTO users (username, password_hash, role, full_name, phone, email) VALUES
('admin', SHA2('admin123', 256), 'ADMIN', 'System Administrator', '9000000001', 'admin@swiftbus.local'),
('user', SHA2('user123', 256), 'USER', 'Demo Passenger', '9876543210', 'user@swiftbus.local');

INSERT IGNORE INTO buses (bus_no, ac, capacity, driver_name, from_location, to_location, duration, fare) VALUES
(1, TRUE, 12, 'Ramesh Kumar', 'Chennai', 'Bengaluru', '6h 30m', 750),
(2, TRUE, 20, 'Suresh Babu', 'Chennai', 'Madurai', '8h 00m', 850),
(3, FALSE, 16, 'Karthik Raja', 'Coimbatore', 'Chennai', '9h 15m', 500);

