import java.sql.SQLException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Scanner;

public class busdemo {
    private static final String DATE_PATTERN = "dd/MM/yyyy";

    public static void main(String[] args) {
        BusDAO busDao = new BusDAO();
        BookingDAO bookingDao = new BookingDAO();
        AuthService authService = new AuthService();
        Scanner sc = new Scanner(System.in);

        System.out.println("=================================================");
        System.out.println("          BUS RESERVATION SYSTEM");
        System.out.println("Storage: " + DBConnection.getStorageModeLabel());
        System.out.println("=================================================");

        boolean appRunning = true;
        while (appRunning) {
            User currentUser = promptAuthMenu(sc, authService);
            if (currentUser == null) {
                appRunning = false;
                System.out.println("Thank you for using Bus Reservation System. Goodbye!");
                break;
            }

            if (currentUser.isAdmin()) {
                runAdminSession(sc, currentUser, busDao, bookingDao, authService);
            } else {
                runUserSession(sc, currentUser, busDao, bookingDao);
            }
        }

        sc.close();
    }

    private static User promptAuthMenu(Scanner sc, AuthService authService) {
        while (true) {
            System.out.println("\n================ LOGIN MENU ================");
            System.out.println("1. User Login");
            System.out.println("2. Admin Login");
            System.out.println("3. Register New User");
            System.out.println("4. Exit");
            System.out.println("Demo Accounts -> User: user/user123 | Admin: admin/admin123");
            System.out.println("============================================");

            Integer choice = readInt(sc, "Choose an option (1-4): ");
            if (choice == null || choice == 4) {
                return null;
            }

            try {
                switch (choice) {
                    case 1: {
                        User loggedIn = handleLogin(sc, authService, User.ROLE_USER);
                        if (loggedIn != null) {
                            return loggedIn;
                        }
                        break;
                    }
                    case 2: {
                        User loggedIn = handleLogin(sc, authService, User.ROLE_ADMIN);
                        if (loggedIn != null) {
                            return loggedIn;
                        }
                        break;
                    }
                    case 3:
                        handleRegister(sc, authService);
                        break;
                    default:
                        System.out.println("Invalid option. Please choose 1 to 4.");
                }
            } catch (SQLException e) {
                System.out.println("Database error during authentication: " + e.getMessage());
            }
        }
    }

    private static User handleLogin(Scanner sc, AuthService authService, String role) throws SQLException {
        String label = User.ROLE_ADMIN.equals(role) ? "Admin" : "User";
        String username = readNonEmptyLine(sc, "Enter " + label + " Username: ");
        String password = readNonEmptyLine(sc, "Enter Password: ");
        if (username == null || password == null) {
            return null;
        }

        User user = authService.login(username, password, role);
        if (user == null) {
            System.out.println("Invalid " + label + " credentials. Please try again.");
            return null;
        }

        System.out.println("\nWelcome, " + user.getFullName() + " (" + user.getRole() + ")!");
        return user;
    }

    private static void handleRegister(Scanner sc, AuthService authService) throws SQLException {
        String username = readNonEmptyLine(sc, "Choose Username: ");
        if (username == null) {
            return;
        }
        if (authService.findByUsername(username) != null) {
            System.out.println("Username already taken. Please choose another.");
            return;
        }

        String password;
        while (true) {
            password = readNonEmptyLine(sc, "Choose Password (min 4 chars): ");
            if (password == null) {
                return;
            }
            if (password.length() >= 4) {
                break;
            }
            System.out.println("Password must be at least 4 characters.");
        }

        String fullName = readNonEmptyLine(sc, "Enter Full Name: ");
        String phone = readValidPhone(sc);
        String email = readValidEmail(sc);
        if (fullName == null || phone == null || email == null) {
            return;
        }

        if (authService.registerUser(username, password, fullName, phone, email)) {
            System.out.println("Registration successful! You can now log in via User Login.");
        } else {
            System.out.println("Could not register user. Please check your details.");
        }
    }

    private static void runUserSession(Scanner sc, User currentUser, BusDAO busDao, BookingDAO bookingDao) {
        try {
            busDao.displayBusInfo();
        } catch (SQLException e) {
            System.out.println("Database error loading buses: " + e.getMessage());
        }

        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println("\n------------- USER MENU (" + currentUser.getUsername() + ") -------------");
            System.out.println("1. Book Ticket");
            System.out.println("2. Cancel My Booking");
            System.out.println("3. Display Available Seats by Date");
            System.out.println("4. View All Buses");
            System.out.println("5. Search Buses by Route (From -> To)");
            System.out.println("6. View My Bookings");
            System.out.println("7. Logout");
            System.out.println("--------------------------------------------------");

            Integer choice = readInt(sc, "Choose an option (1-7): ");
            if (choice == null) {
                break;
            }

            try {
                switch (choice) {
                    case 1:
                        handleBookTicket(sc, currentUser, busDao, bookingDao);
                        break;
                    case 2:
                        handleCancelBooking(sc, currentUser, busDao, bookingDao);
                        break;
                    case 3:
                        handleCheckAvailableSeats(sc, busDao, bookingDao);
                        break;
                    case 4:
                        busDao.displayBusInfo();
                        break;
                    case 5:
                        handleSearchBuses(sc, busDao);
                        break;
                    case 6:
                        handleViewBookings(currentUser, busDao, bookingDao);
                        break;
                    case 7:
                        loggedIn = false;
                        System.out.println("Logged out from " + currentUser.getUsername() + ".");
                        break;
                    default:
                        System.out.println("Invalid option. Please choose 1 to 7.");
                }
            } catch (SQLException e) {
                System.out.println("Database error: " + e.getMessage());
            } catch (IllegalStateException e) {
                System.out.println("Input ended. Logging out.");
                break;
            } catch (Exception e) {
                System.out.println("Unexpected error: " + e.getMessage());
            }
        }
    }

    private static void runAdminSession(Scanner sc, User currentUser, BusDAO busDao, BookingDAO bookingDao, AuthService authService) {
        try {
            busDao.displayBusInfo();
        } catch (SQLException e) {
            System.out.println("Database error loading buses: " + e.getMessage());
        }

        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println("\n------------- ADMIN MENU (" + currentUser.getUsername() + ") -------------");
            System.out.println("1. Book Ticket");
            System.out.println("2. Cancel Any Booking");
            System.out.println("3. Display Available Seats by Date");
            System.out.println("4. Add New Bus Info");
            System.out.println("5. View All Buses");
            System.out.println("6. Search Buses by Route (From -> To)");
            System.out.println("7. View All Bookings");
            System.out.println("8. View Registered Users");
            System.out.println("9. Logout");
            System.out.println("---------------------------------------------------");

            Integer choice = readInt(sc, "Choose an option (1-9): ");
            if (choice == null) {
                break;
            }

            try {
                switch (choice) {
                    case 1:
                        handleBookTicket(sc, currentUser, busDao, bookingDao);
                        break;
                    case 2:
                        handleCancelBooking(sc, currentUser, busDao, bookingDao);
                        break;
                    case 3:
                        handleCheckAvailableSeats(sc, busDao, bookingDao);
                        break;
                    case 4:
                        handleAddNewBus(sc, busDao);
                        break;
                    case 5:
                        busDao.displayBusInfo();
                        break;
                    case 6:
                        handleSearchBuses(sc, busDao);
                        break;
                    case 7:
                        handleViewBookings(currentUser, busDao, bookingDao);
                        break;
                    case 8:
                        handleViewUsers(authService);
                        break;
                    case 9:
                        loggedIn = false;
                        System.out.println("Admin logged out.");
                        break;
                    default:
                        System.out.println("Invalid option. Please choose 1 to 9.");
                }
            } catch (SQLException e) {
                System.out.println("Database error: " + e.getMessage());
            } catch (IllegalStateException e) {
                System.out.println("Input ended. Logging out.");
                break;
            } catch (Exception e) {
                System.out.println("Unexpected error: " + e.getMessage());
            }
        }
    }

    private static void handleBookTicket(Scanner sc, User currentUser, BusDAO busDao, BookingDAO bookingDao) throws SQLException {
        busDao.displayBusInfo();
        bus selectedBus = promptForExistingBus(sc, busDao);
        if (selectedBus == null) {
            return;
        }

        Date travelDate = promptForDate(sc);
        if (travelDate == null) {
            return;
        }

        List<Integer> bookedSeats = bookingDao.getBookedSeats(selectedBus.getBusNo(), travelDate);
        int availableCount = selectedBus.getCapacity() - bookedSeats.size();
        if (availableCount <= 0) {
            System.out.println("Sorry, Bus " + selectedBus.getBusNo() + " is completely full on " + formatDate(travelDate) + ".");
            return;
        }

        displaySeatGrid(selectedBus, travelDate, bookedSeats);

        int seatNo = promptForSeat(sc, selectedBus.getCapacity(), bookedSeats);
        if (seatNo == -1) {
            return;
        }

        Passenger passenger = Passenger.readFromScanner(sc);
        String bookingNumber = bookingDao.generateBookingNumber();
        Booking booking = new Booking(
            bookingNumber,
            passenger,
            selectedBus.getBusNo(),
            seatNo,
            travelDate,
            currentUser.getUsername()
        );

        if (bookingDao.addBooking(booking)) {
            System.out.println("\nBooking Confirmed! Your Booking Number is: " + bookingNumber);
            EmailService.sendBookingConfirmation(booking, selectedBus);
        } else {
            System.out.println("Could not complete booking: seat " + seatNo + " was just taken. Please try again.");
        }
    }

    private static void handleCancelBooking(Scanner sc, User currentUser, BusDAO busDao, BookingDAO bookingDao) throws SQLException {
        String bookingNumber = readNonEmptyLine(sc, "Enter Booking Number to cancel (e.g. BK1001): ");
        if (bookingNumber == null) {
            return;
        }

        Booking existing = bookingDao.getBookingByNumber(bookingNumber);
        if (existing == null) {
            System.out.println("No booking found with Booking Number: " + bookingNumber);
            return;
        }

        if (!currentUser.isAdmin() && !existing.getBookedBy().equalsIgnoreCase(currentUser.getUsername())) {
            System.out.println("Permission denied: You can only cancel bookings made under your account (" + currentUser.getUsername() + ").");
            return;
        }

        Booking cancelled = bookingDao.cancelBooking(bookingNumber);
        if (cancelled == null) {
            System.out.println("Could not cancel booking " + bookingNumber + ".");
            return;
        }

        bus busInfo = busDao.getBusByNo(cancelled.getBusNo());
        System.out.println("Booking " + cancelled.getBookingNumber() + " has been cancelled. Seat " + cancelled.getSeatNo() + " is now available.");
        EmailService.sendCancellationConfirmation(cancelled, busInfo);
    }

    private static void handleCheckAvailableSeats(Scanner sc, BusDAO busDao, BookingDAO bookingDao) throws SQLException {
        busDao.displayBusInfo();
        bus selectedBus = promptForExistingBus(sc, busDao);
        if (selectedBus == null) {
            return;
        }

        Date travelDate = promptForDate(sc);
        if (travelDate == null) {
            return;
        }

        List<Integer> bookedSeats = bookingDao.getBookedSeats(selectedBus.getBusNo(), travelDate);
        displaySeatGrid(selectedBus, travelDate, bookedSeats);
    }

    private static void handleAddNewBus(Scanner sc, BusDAO busDao) throws SQLException {
        Integer busNo = readPositiveInt(sc, "Enter New Bus No: ");
        if (busNo == null || busNo == 0) {
            System.out.println("Bus No must be greater than 0.");
            return;
        }
        if (busDao.getBusByNo(busNo) != null) {
            System.out.println("Bus No " + busNo + " already exists.");
            return;
        }

        Boolean ac = readYesNo(sc, "Is AC available? (yes/no): ");
        if (ac == null) {
            return;
        }

        Integer capacity = readPositiveInt(sc, "Enter Seat Capacity (1-60): ");
        if (capacity == null || capacity < 1 || capacity > 60) {
            System.out.println("Capacity must be between 1 and 60.");
            return;
        }

        String driverName = readNonEmptyLine(sc, "Enter Driver Name: ");
        String from = readNonEmptyLine(sc, "Enter From Location: ");
        String to = readNonEmptyLine(sc, "Enter To Location: ");
        String duration = readNonEmptyLine(sc, "Enter Journey Duration (e.g. 6h 30m): ");
        Integer fare = readPositiveInt(sc, "Enter Ticket Fare (Rs.): ");
        if (driverName == null || from == null || to == null || duration == null || fare == null || fare == 0) {
            System.out.println("Invalid bus details or fare.");
            return;
        }

        bus newBus = new bus(busNo, ac, capacity, driverName, from, to, duration, fare);
        if (busDao.addBus(newBus)) {
            System.out.println("New bus added successfully:");
            newBus.displayBusInfo();
        } else {
            System.out.println("Failed to add bus.");
        }
    }

    private static void handleSearchBuses(Scanner sc, BusDAO busDao) throws SQLException {
        System.out.print("Enter From location (or leave blank for any): ");
        if (!sc.hasNextLine()) {
            return;
        }
        String from = sc.nextLine().trim();

        System.out.print("Enter To location (or leave blank for any): ");
        if (!sc.hasNextLine()) {
            return;
        }
        String to = sc.nextLine().trim();

        List<bus> results = busDao.searchBuses(from, to);
        busDao.displayBusList(results, "MATCHING BUSES");
    }

    private static void handleViewBookings(User currentUser, BusDAO busDao, BookingDAO bookingDao) throws SQLException {
        List<Booking> bookings = currentUser.isAdmin()
            ? bookingDao.getAllBookings()
            : bookingDao.getBookingsByUser(currentUser.getUsername());

        if (bookings.isEmpty()) {
            System.out.println(currentUser.isAdmin() ? "No bookings found." : "You have no bookings yet.");
            return;
        }
        System.out.println("\n================ " + (currentUser.isAdmin() ? "ALL BOOKINGS" : "MY BOOKINGS") + " ================");
        for (Booking b : bookings) {
            b.displayBookingInfo(busDao.getBusByNo(b.getBusNo()));
        }
        System.out.println("==============================================");
    }

    private static void handleViewUsers(AuthService authService) throws SQLException {
        List<User> users = authService.getAllUsers();
        System.out.println("\n================ REGISTERED USERS ================");
        for (User u : users) {
            System.out.printf("Username: %-12s | Role: %-5s | Name: %-18s | Email: %s%n",
                u.getUsername(), u.getRole(), u.getFullName(), u.getEmail());
        }
        System.out.println("==================================================");
    }

    private static void displaySeatGrid(bus selectedBus, Date travelDate, List<Integer> bookedSeats) {
        int capacity = selectedBus.getCapacity();
        int available = capacity - bookedSeats.size();
        System.out.println("\n--- Seat Availability for Bus " + selectedBus.getBusNo()
            + " (" + selectedBus.getFromLocation() + " -> " + selectedBus.getToLocation()
            + ") on " + formatDate(travelDate) + " ---");
        System.out.println("Driver: " + selectedBus.getDriverName()
            + " | Duration: " + selectedBus.getDuration()
            + " | Available: " + available + "/" + capacity);
        System.out.println("Legend: [NN] = Available, [XX] = Booked");

        for (int seat = 1; seat <= capacity; seat++) {
            if (bookedSeats.contains(seat)) {
                System.out.print("[XX] ");
            } else {
                System.out.printf("[%02d] ", seat);
            }
            if (seat % 4 == 0 || seat == capacity) {
                System.out.println();
            } else if (seat % 2 == 0) {
                System.out.print("  ");
            }
        }
    }

    private static bus promptForExistingBus(Scanner sc, BusDAO busDao) throws SQLException {
        while (true) {
            Integer busNo = readPositiveInt(sc, "Enter Bus No (or 0 to cancel): ");
            if (busNo == null || busNo == 0) {
                return null;
            }
            bus found = busDao.getBusByNo(busNo);
            if (found != null) {
                return found;
            }
            System.out.println("Bus No " + busNo + " not found. Please try again.");
        }
    }

    private static int promptForSeat(Scanner sc, int capacity, List<Integer> bookedSeats) {
        while (true) {
            Integer seatNo = readPositiveInt(sc, "Choose Seat Number (1-" + capacity + "): ");
            if (seatNo == null) {
                return -1;
            }
            if (seatNo < 1 || seatNo > capacity) {
                System.out.println("Seat number must be between 1 and " + capacity + ".");
            } else if (bookedSeats.contains(seatNo)) {
                System.out.println("Seat " + seatNo + " is already booked. Please choose another seat.");
            } else {
                return seatNo;
            }
        }
    }

    private static Date promptForDate(Scanner sc) {
        SimpleDateFormat sdf = new SimpleDateFormat(DATE_PATTERN);
        sdf.setLenient(false);
        while (true) {
            String input = readNonEmptyLine(sc, "Enter Travel Date (dd/MM/yyyy): ");
            if (input == null) {
                return null;
            }
            try {
                return sdf.parse(input);
            } catch (ParseException e) {
                System.out.println("Invalid date. Please use dd/MM/yyyy format (e.g. 15/12/2026).");
            }
        }
    }

    private static String readValidPhone(Scanner sc) {
        while (true) {
            String phone = readNonEmptyLine(sc, "Enter Phone Number: ");
            if (phone == null) {
                return null;
            }
            if (Passenger.isValidPhone(phone)) {
                return phone;
            }
            System.out.println("Invalid phone number. Enter 7-15 digits.");
        }
    }

    private static String readValidEmail(Scanner sc) {
        while (true) {
            String email = readNonEmptyLine(sc, "Enter Email Address: ");
            if (email == null) {
                return null;
            }
            if (Passenger.isValidEmail(email)) {
                return email;
            }
            System.out.println("Invalid email format (example: user@example.com).");
        }
    }

    private static Integer readInt(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!sc.hasNextLine()) {
                return null;
            }
            String line = sc.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a whole number.");
            }
        }
    }

    private static Integer readPositiveInt(Scanner sc, String prompt) {
        while (true) {
            Integer value = readInt(sc, prompt);
            if (value == null) {
                return null;
            }
            if (value >= 0) {
                return value;
            }
            System.out.println("Please enter a non-negative number.");
        }
    }

    private static Boolean readYesNo(Scanner sc, String prompt) {
        while (true) {
            String input = readNonEmptyLine(sc, prompt);
            if (input == null) {
                return null;
            }
            if (input.equalsIgnoreCase("yes") || input.equalsIgnoreCase("y") || input.equalsIgnoreCase("true")) {
                return true;
            }
            if (input.equalsIgnoreCase("no") || input.equalsIgnoreCase("n") || input.equalsIgnoreCase("false")) {
                return false;
            }
            System.out.println("Please enter yes or no.");
        }
    }

    private static String readNonEmptyLine(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!sc.hasNextLine()) {
                return null;
            }
            String value = sc.nextLine().trim();
            if (!value.isEmpty() && !value.contains("|")) {
                return value;
            }
            System.out.println("Value cannot be empty or contain '|'.");
        }
    }

    private static String formatDate(Date date) {
        return new SimpleDateFormat(DATE_PATTERN).format(date);
    }
}
