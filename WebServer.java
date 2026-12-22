import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class WebServer {
    private static final int DEFAULT_PORT = 8080;
    private static final String WEB_ROOT = "web";

    private static final BusDAO busDao = new BusDAO();
    private static final BookingDAO bookingDao = new BookingDAO();
    private static final AuthService authService = new AuthService();

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                port = DEFAULT_PORT;
            }
        }

        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/status", WebServer::handleStatus);
        server.createContext("/api/login", WebServer::handleLogin);
        server.createContext("/api/register", WebServer::handleRegister);
        server.createContext("/api/buses", WebServer::handleBuses);
        server.createContext("/api/seats", WebServer::handleSeats);
        server.createContext("/api/bookings/cancel", WebServer::handleCancelBooking);
        server.createContext("/api/bookings", WebServer::handleBookings);
        server.createContext("/api/users", WebServer::handleUsers);
        server.createContext("/", WebServer::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("=================================================");
        System.out.println("  SwiftBus Web Server running on port " + port);
        System.out.println("  Desktop URL : http://localhost:" + port);
        System.out.println("  Storage     : " + DBConnection.getStorageModeLabel());
        System.out.println("  Press Ctrl+C to stop.");
        System.out.println("=================================================");
    }

    private static void handleStatus(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String json = "{\"ok\":true,\"storage\":\"" + jsonEscape(DBConnection.getStorageModeLabel()) + "\"}";
        sendJson(ex, 200, json);
    }

    private static void handleLogin(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method not allowed");
            return;
        }
        Map<String, String> params = parseFormBody(ex);
        String username = params.getOrDefault("username", "").trim();
        String password = params.getOrDefault("password", "");
        String role = params.getOrDefault("role", "USER").trim();

        try {
            User user = authService.login(username, password, role);
            if (user == null) {
                sendError(ex, 401, "Invalid credentials for " + role + " login.");
                return;
            }
            sendJson(ex, 200, "{\"user\":" + userToJson(user) + "}");
        } catch (SQLException e) {
            sendError(ex, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleRegister(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method not allowed");
            return;
        }
        Map<String, String> params = parseFormBody(ex);
        String username = params.getOrDefault("username", "").trim().toLowerCase();
        String password = params.getOrDefault("password", "");
        String fullName = params.getOrDefault("fullName", "").trim();
        String phone = params.getOrDefault("phone", "").trim();
        String email = params.getOrDefault("email", "").trim();

        if (username.length() < 3 || password.length() < 4 || fullName.isEmpty()
            || !Passenger.isValidPhone(phone) || !Passenger.isValidEmail(email)) {
            sendError(ex, 400, "Invalid registration fields.");
            return;
        }

        try {
            if (authService.findByUsername(username) != null) {
                sendError(ex, 409, "Username already taken.");
                return;
            }
            if (!authService.registerUser(username, password, fullName, phone, email)) {
                sendError(ex, 400, "Could not register user.");
                return;
            }
            User created = authService.findByUsername(username);
            sendJson(ex, 201, "{\"user\":" + userToJson(created) + "}");
        } catch (SQLException e) {
            sendError(ex, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleBuses(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String method = ex.getRequestMethod();
        try {
            if ("GET".equalsIgnoreCase(method)) {
                List<bus> buses = busDao.getAllBuses();
                StringBuilder sb = new StringBuilder("{\"buses\":[");
                for (int i = 0; i < buses.size(); i++) {
                    if (i > 0) sb.append(",");
                    sb.append(busToJson(buses.get(i)));
                }
                sb.append("]}");
                sendJson(ex, 200, sb.toString());
                return;
            }
            if ("POST".equalsIgnoreCase(method)) {
                Map<String, String> params = parseFormBody(ex);
                String actorRole = params.getOrDefault("actorRole", "");
                if (!"ADMIN".equalsIgnoreCase(actorRole)) {
                    sendError(ex, 403, "Only administrators can add buses.");
                    return;
                }
                int busNo = Integer.parseInt(params.getOrDefault("busNo", "0"));
                boolean ac = Boolean.parseBoolean(params.getOrDefault("ac", "true"));
                int capacity = Integer.parseInt(params.getOrDefault("capacity", "0"));
                String driverName = params.getOrDefault("driverName", "").trim();
                String from = params.getOrDefault("from", "").trim();
                String to = params.getOrDefault("to", "").trim();
                String duration = params.getOrDefault("duration", "").trim();
                int fare = Integer.parseInt(params.getOrDefault("fare", ac ? "750" : "500"));

                if (busNo < 1 || capacity < 1 || capacity > 60 || fare < 1
                    || driverName.isEmpty() || from.isEmpty() || to.isEmpty() || duration.isEmpty()) {
                    sendError(ex, 400, "All bus fields are required (capacity 1-60, fare > 0).");
                    return;
                }
                bus newBus = new bus(busNo, ac, capacity, driverName, from, to, duration, fare);
                if (!busDao.addBus(newBus)) {
                    sendError(ex, 409, "Bus #" + busNo + " already exists.");
                    return;
                }
                sendJson(ex, 201, "{\"bus\":" + busToJson(newBus) + "}");
                return;
            }
            sendError(ex, 405, "Method not allowed");
        } catch (NumberFormatException e) {
            sendError(ex, 400, "Invalid number in bus request.");
        } catch (SQLException e) {
            sendError(ex, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleSeats(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        Map<String, String> query = parseQuery(ex.getRequestURI().getRawQuery());
        try {
            int busNo = Integer.parseInt(query.getOrDefault("busNo", "0"));
            Date travelDate = parseIsoDate(query.getOrDefault("date", ""));
            List<Integer> seats = bookingDao.getBookedSeats(busNo, travelDate);
            StringBuilder sb = new StringBuilder("{\"bookedSeats\":[");
            for (int i = 0; i < seats.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(seats.get(i));
            }
            sb.append("]}");
            sendJson(ex, 200, sb.toString());
        } catch (NumberFormatException | ParseException e) {
            sendError(ex, 400, "Valid busNo and date (YYYY-MM-DD) are required.");
        } catch (SQLException e) {
            sendError(ex, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleBookings(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String method = ex.getRequestMethod();
        try {
            if ("GET".equalsIgnoreCase(method)) {
                Map<String, String> query = parseQuery(ex.getRequestURI().getRawQuery());
                String username = query.getOrDefault("username", "");
                String role = query.getOrDefault("role", "USER");
                List<Booking> bookings = "ADMIN".equalsIgnoreCase(role)
                    ? bookingDao.getAllBookings()
                    : bookingDao.getBookingsByUser(username);
                StringBuilder sb = new StringBuilder("{\"bookings\":[");
                for (int i = 0; i < bookings.size(); i++) {
                    if (i > 0) sb.append(",");
                    sb.append(bookingToJson(bookings.get(i)));
                }
                sb.append("]}");
                sendJson(ex, 200, sb.toString());
                return;
            }
            if ("POST".equalsIgnoreCase(method)) {
                Map<String, String> params = parseFormBody(ex);
                int busNo = Integer.parseInt(params.getOrDefault("busNo", "0"));
                int seatNo = Integer.parseInt(params.getOrDefault("seatNo", "0"));
                Date travelDate = parseIsoDate(params.getOrDefault("date", ""));
                String name = params.getOrDefault("name", "").trim();
                int age = Integer.parseInt(params.getOrDefault("age", "0"));
                String gender = params.getOrDefault("gender", "").trim();
                String phone = params.getOrDefault("phone", "").trim();
                String email = params.getOrDefault("email", "").trim();
                String bookedBy = params.getOrDefault("bookedBy", "guest").trim();

                bus selectedBus = busDao.getBusByNo(busNo);
                if (selectedBus == null) {
                    sendError(ex, 404, "Bus #" + busNo + " not found.");
                    return;
                }
                if (name.isEmpty() || age < 1 || age > 120 || gender.isEmpty()
                    || !Passenger.isValidPhone(phone) || !Passenger.isValidEmail(email)) {
                    sendError(ex, 400, "Invalid passenger details.");
                    return;
                }
                if (!bookingDao.isSeatAvailable(busNo, seatNo, travelDate, selectedBus.getCapacity())) {
                    sendError(ex, 409, "Seat " + seatNo + " is unavailable or already booked.");
                    return;
                }

                String bookingNumber = bookingDao.generateBookingNumber();
                Passenger passenger = new Passenger(name, age, gender, phone, email);
                Booking booking = new Booking(bookingNumber, passenger, busNo, seatNo, travelDate, bookedBy);

                if (!bookingDao.addBooking(booking)) {
                    sendError(ex, 409, "Seat " + seatNo + " was just booked by someone else.");
                    return;
                }

                String emailBody = EmailService.sendBookingConfirmation(booking, selectedBus);
                String json = "{\"booking\":" + bookingToJson(booking)
                    + ",\"emailBody\":\"" + jsonEscape(emailBody) + "\"}";
                sendJson(ex, 201, json);
                return;
            }
            sendError(ex, 405, "Method not allowed");
        } catch (NumberFormatException | ParseException e) {
            sendError(ex, 400, "Invalid booking parameters.");
        } catch (SQLException e) {
            sendError(ex, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleCancelBooking(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method not allowed");
            return;
        }
        Map<String, String> params = parseFormBody(ex);
        String bookingNumber = params.getOrDefault("bookingNumber", "").trim();
        String username = params.getOrDefault("username", "").trim();
        String role = params.getOrDefault("role", "USER").trim();

        try {
            Booking existing = bookingDao.getBookingByNumber(bookingNumber);
            if (existing == null) {
                sendError(ex, 404, "No booking found with number " + bookingNumber);
                return;
            }
            if (!"ADMIN".equalsIgnoreCase(role) && !existing.getBookedBy().equalsIgnoreCase(username)) {
                sendError(ex, 403, "You can only cancel your own bookings.");
                return;
            }
            Booking cancelled = bookingDao.cancelBooking(bookingNumber);
            bus busInfo = busDao.getBusByNo(cancelled.getBusNo());
            String emailBody = EmailService.sendCancellationConfirmation(cancelled, busInfo);
            String json = "{\"cancelled\":" + bookingToJson(cancelled)
                + ",\"emailBody\":\"" + jsonEscape(emailBody) + "\"}";
            sendJson(ex, 200, json);
        } catch (SQLException e) {
            sendError(ex, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleUsers(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        Map<String, String> query = parseQuery(ex.getRequestURI().getRawQuery());
        if (!"ADMIN".equalsIgnoreCase(query.getOrDefault("role", ""))) {
            sendError(ex, 403, "Admin role required.");
            return;
        }
        try {
            List<User> users = authService.getAllUsers();
            StringBuilder sb = new StringBuilder("{\"users\":[");
            for (int i = 0; i < users.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(userToJson(users.get(i)));
            }
            sb.append("]}");
            sendJson(ex, 200, sb.toString());
        } catch (SQLException e) {
            sendError(ex, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path == null || "/".equals(path)) {
            path = "/index.html";
        }
        if (path.contains("..")) {
            sendError(ex, 403, "Forbidden");
            return;
        }
        File target = new File(WEB_ROOT, path.substring(1));
        if (!target.exists() || target.isDirectory()) {
            sendError(ex, 404, "Not found");
            return;
        }
        String contentType = "text/plain; charset=utf-8";
        if (path.endsWith(".html")) contentType = "text/html; charset=utf-8";
        else if (path.endsWith(".css")) contentType = "text/css; charset=utf-8";
        else if (path.endsWith(".js")) contentType = "application/javascript; charset=utf-8";

        byte[] bytes = Files.readAllBytes(target.toPath());
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static boolean handleCorsPreflight(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            return true;
        }
        return false;
    }

    private static Map<String, String> parseFormBody(HttpExchange ex) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (InputStream is = ex.getRequestBody()) {
            byte[] chunk = new byte[1024];
            int len;
            while ((len = is.read(chunk)) != -1) {
                buffer.write(chunk, 0, len);
            }
        }
        return parseQuery(buffer.toString(StandardCharsets.UTF_8.name()));
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String key = decode(pair.substring(0, idx));
                String val = decode(pair.substring(idx + 1));
                map.put(key, val);
            }
        }
        return map;
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return value;
        }
    }

    private static Date parseIsoDate(String iso) throws ParseException {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setLenient(false);
        return sdf.parse(iso.trim());
    }

    private static String toIsoDate(Date date) {
        return new SimpleDateFormat("yyyy-MM-dd").format(date);
    }

    private static String busToJson(bus b) {
        return "{"
            + "\"busNo\":" + b.getBusNo() + ","
            + "\"ac\":" + b.isAc() + ","
            + "\"capacity\":" + b.getCapacity() + ","
            + "\"driverName\":\"" + jsonEscape(b.getDriverName()) + "\","
            + "\"from\":\"" + jsonEscape(b.getFromLocation()) + "\","
            + "\"to\":\"" + jsonEscape(b.getToLocation()) + "\","
            + "\"duration\":\"" + jsonEscape(b.getDuration()) + "\","
            + "\"fare\":" + b.getFare()
            + "}";
    }

    private static String userToJson(User u) {
        return "{"
            + "\"username\":\"" + jsonEscape(u.getUsername()) + "\","
            + "\"role\":\"" + jsonEscape(u.getRole()) + "\","
            + "\"fullName\":\"" + jsonEscape(u.getFullName()) + "\","
            + "\"phone\":\"" + jsonEscape(u.getPhone()) + "\","
            + "\"email\":\"" + jsonEscape(u.getEmail()) + "\""
            + "}";
    }

    private static String bookingToJson(Booking b) {
        Passenger p = b.getPassenger();
        return "{"
            + "\"bookingNumber\":\"" + jsonEscape(b.getBookingNumber()) + "\","
            + "\"busNo\":" + b.getBusNo() + ","
            + "\"seatNo\":" + b.getSeatNo() + ","
            + "\"date\":\"" + toIsoDate(b.getDate()) + "\","
            + "\"bookedBy\":\"" + jsonEscape(b.getBookedBy()) + "\","
            + "\"passenger\":{"
                + "\"name\":\"" + jsonEscape(p.getName()) + "\","
                + "\"age\":" + p.getAge() + ","
                + "\"gender\":\"" + jsonEscape(p.getGender()) + "\","
                + "\"phone\":\"" + jsonEscape(p.getPhone()) + "\","
                + "\"email\":\"" + jsonEscape(p.getEmail()) + "\""
            + "}"
            + "}";
    }

    private static String jsonEscape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\r", "\\r")
            .replace("\n", "\\n");
    }

    private static void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, "{\"error\":\"" + jsonEscape(message) + "\"}");
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
