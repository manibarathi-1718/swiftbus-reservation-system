import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class BookingDAO {
    private static final String BOOKING_DB_FILE = "data" + File.separator + "bookings.db";
    private static final String DATE_FORMAT = "dd/MM/yyyy";

    public BookingDAO() {
        if (!DBConnection.isJdbcAvailable()) {
            ensureLocalFileExists();
        }
    }

    public String generateBookingNumber() throws SQLException {
        int maxNum = 1000;
        for (Booking b : getAllBookings()) {
            String code = b.getBookingNumber();
            if (code != null && code.startsWith("BK")) {
                try {
                    int n = Integer.parseInt(code.substring(2));
                    if (n > maxNum) {
                        maxNum = n;
                    }
                } catch (NumberFormatException ignored) {
                    // Skip non-standard IDs
                }
            }
        }
        return "BK" + (maxNum + 1);
    }

    public List<Integer> getBookedSeats(int busNo, Date date) throws SQLException {
        List<Integer> seats = new ArrayList<>();
        if (DBConnection.isJdbcAvailable()) {
            String query = "SELECT seat_no FROM bookings WHERE bus_no = ? AND travel_date = ? ORDER BY seat_no";
            try (Connection con = DBConnection.getConnection();
                 PreparedStatement pst = con.prepareStatement(query)) {
                pst.setInt(1, busNo);
                pst.setDate(2, new java.sql.Date(date.getTime()));
                try (ResultSet rs = pst.executeQuery()) {
                    while (rs.next()) {
                        seats.add(rs.getInt("seat_no"));
                    }
                }
            }
            return seats;
        }

        String targetDate = formatDate(date);
        for (Booking b : getAllBookingsFromFile()) {
            if (b.getBusNo() == busNo && formatDate(b.getDate()).equals(targetDate)) {
                seats.add(b.getSeatNo());
            }
        }
        return seats;
    }

    public int getAvailableSeatCount(int busNo, Date date, int capacity) throws SQLException {
        return Math.max(0, capacity - getBookedSeats(busNo, date).size());
    }

    public boolean isSeatAvailable(int busNo, int seatNo, Date date, int capacity) throws SQLException {
        if (seatNo < 1 || seatNo > capacity) {
            return false;
        }
        return !getBookedSeats(busNo, date).contains(seatNo);
    }

    public boolean addBooking(Booking booking) throws SQLException {
        if (DBConnection.isJdbcAvailable()) {
            String query = "INSERT INTO bookings (booking_number, bus_no, seat_no, travel_date, passenger_name, passenger_age, passenger_gender, passenger_phone, passenger_email, booked_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection con = DBConnection.getConnection();
                 PreparedStatement pst = con.prepareStatement(query)) {
                Passenger p = booking.getPassenger();
                pst.setString(1, booking.getBookingNumber());
                pst.setInt(2, booking.getBusNo());
                pst.setInt(3, booking.getSeatNo());
                pst.setDate(4, new java.sql.Date(booking.getDate().getTime()));
                pst.setString(5, p.getName());
                pst.setInt(6, p.getAge());
                pst.setString(7, p.getGender());
                pst.setString(8, p.getPhone());
                pst.setString(9, p.getEmail());
                pst.setString(10, booking.getBookedBy());
                return pst.executeUpdate() > 0;
            }
        }

        List<Booking> all = getAllBookingsFromFile();
        String targetDate = formatDate(booking.getDate());
        for (Booking existing : all) {
            if (existing.getBusNo() == booking.getBusNo()
                && existing.getSeatNo() == booking.getSeatNo()
                && formatDate(existing.getDate()).equals(targetDate)) {
                return false;
            }
        }
        all.add(booking);
        saveBookingsToFile(all);
        return true;
    }

    public List<Booking> getAllBookings() throws SQLException {
        if (DBConnection.isJdbcAvailable()) {
            return getAllBookingsFromJdbc();
        }
        return getAllBookingsFromFile();
    }

    public List<Booking> getBookingsByUser(String username) throws SQLException {
        List<Booking> result = new ArrayList<>();
        for (Booking b : getAllBookings()) {
            if (b.getBookedBy().equalsIgnoreCase(username)) {
                result.add(b);
            }
        }
        return result;
    }

    public Booking getBookingByNumber(String bookingNumber) throws SQLException {
        for (Booking b : getAllBookings()) {
            if (b.getBookingNumber().equalsIgnoreCase(bookingNumber.trim())) {
                return b;
            }
        }
        return null;
    }

    public Booking cancelBooking(String bookingNumber) throws SQLException {
        Booking target = getBookingByNumber(bookingNumber);
        if (target == null) {
            return null;
        }
        if (DBConnection.isJdbcAvailable()) {
            String query = "DELETE FROM bookings WHERE booking_number = ?";
            try (Connection con = DBConnection.getConnection();
                 PreparedStatement pst = con.prepareStatement(query)) {
                pst.setString(1, target.getBookingNumber());
                pst.executeUpdate();
            }
            return target;
        }

        List<Booking> all = getAllBookingsFromFile();
        all.removeIf(b -> b.getBookingNumber().equalsIgnoreCase(target.getBookingNumber()));
        saveBookingsToFile(all);
        return target;
    }

    private List<Booking> getAllBookingsFromJdbc() throws SQLException {
        List<Booking> list = new ArrayList<>();
        String query = "SELECT booking_number, bus_no, seat_no, travel_date, passenger_name, passenger_age, passenger_gender, passenger_phone, passenger_email, booked_by FROM bookings ORDER BY travel_date, bus_no, seat_no";
        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(query)) {
            while (rs.next()) {
                Passenger p = new Passenger(
                    rs.getString("passenger_name"),
                    rs.getInt("passenger_age"),
                    rs.getString("passenger_gender"),
                    rs.getString("passenger_phone"),
                    rs.getString("passenger_email")
                );
                list.add(new Booking(
                    rs.getString("booking_number"),
                    p,
                    rs.getInt("bus_no"),
                    rs.getInt("seat_no"),
                    new Date(rs.getDate("travel_date").getTime()),
                    rs.getString("booked_by")
                ));
            }
        }
        return list;
    }

    private void ensureLocalFileExists() {
        File file = new File(BOOKING_DB_FILE);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        if (!file.exists()) {
            try {
                file.createNewFile();
            } catch (IOException e) {
                System.out.println("Error initializing booking database: " + e.getMessage());
            }
        }
    }

    private List<Booking> getAllBookingsFromFile() {
        ensureLocalFileExists();
        List<Booking> list = new ArrayList<>();
        File file = new File(BOOKING_DB_FILE);
        SimpleDateFormat sdf = new SimpleDateFormat(DATE_FORMAT);
        sdf.setLenient(false);

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\|", -1);
                if (parts.length >= 9) {
                    Passenger p = new Passenger(
                        parts[4],
                        Integer.parseInt(parts[5]),
                        parts[6],
                        parts[7],
                        parts[8]
                    );
                    Date travelDate = sdf.parse(parts[3]);
                    String bookedBy = parts.length >= 10 ? parts[9] : "guest";
                    list.add(new Booking(
                        parts[0],
                        p,
                        Integer.parseInt(parts[1]),
                        Integer.parseInt(parts[2]),
                        travelDate,
                        bookedBy
                    ));
                }
            }
        } catch (IOException | NumberFormatException | ParseException e) {
            System.out.println("Error reading booking database: " + e.getMessage());
        }
        return list;
    }

    private void saveBookingsToFile(List<Booking> bookings) {
        ensureLocalFileExists();
        File file = new File(BOOKING_DB_FILE);
        try (PrintWriter pw = new PrintWriter(new FileWriter(file))) {
            for (Booking b : bookings) {
                Passenger p = b.getPassenger();
                pw.println(
                    sanitize(b.getBookingNumber()) + "|" +
                    b.getBusNo() + "|" +
                    b.getSeatNo() + "|" +
                    formatDate(b.getDate()) + "|" +
                    sanitize(p.getName()) + "|" +
                    p.getAge() + "|" +
                    sanitize(p.getGender()) + "|" +
                    sanitize(p.getPhone()) + "|" +
                    sanitize(p.getEmail()) + "|" +
                    sanitize(b.getBookedBy())
                );
            }
        } catch (IOException e) {
            System.out.println("Error saving booking database: " + e.getMessage());
        }
    }

    private String formatDate(Date date) {
        return new SimpleDateFormat(DATE_FORMAT).format(date);
    }

    private String sanitize(String value) {
        return value == null ? "" : value.replace("|", "/").trim();
    }
}
