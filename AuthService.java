import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class AuthService {
    private static final String USER_DB_FILE = "data" + File.separator + "users.db";

    public AuthService() {
        if (!DBConnection.isJdbcAvailable()) {
            ensureLocalSeeded();
        }
    }

    public User login(String username, String password, String requiredRole) throws SQLException {
        if (username == null || password == null) {
            return null;
        }
        String hash = hashPassword(password);
        User user = findByUsername(username.trim());
        if (user == null) {
            return null;
        }
        if (!user.getPasswordHash().equals(hash)) {
            return null;
        }
        if (requiredRole != null && !requiredRole.equalsIgnoreCase(user.getRole())) {
            return null;
        }
        return user;
    }

    public boolean registerUser(String username, String password, String fullName, String phone, String email) throws SQLException {
        String cleanUsername = username.trim().toLowerCase();
        if (cleanUsername.isEmpty() || cleanUsername.contains("|") || password.length() < 4) {
            return false;
        }
        if (findByUsername(cleanUsername) != null) {
            return false;
        }

        User newUser = new User(
            cleanUsername,
            hashPassword(password),
            User.ROLE_USER,
            sanitize(fullName),
            sanitize(phone),
            sanitize(email)
        );

        if (DBConnection.isJdbcAvailable()) {
            String query = "INSERT INTO users (username, password_hash, role, full_name, phone, email) VALUES (?, ?, ?, ?, ?, ?)";
            try (Connection con = DBConnection.getConnection();
                 PreparedStatement pst = con.prepareStatement(query)) {
                pst.setString(1, newUser.getUsername());
                pst.setString(2, newUser.getPasswordHash());
                pst.setString(3, newUser.getRole());
                pst.setString(4, newUser.getFullName());
                pst.setString(5, newUser.getPhone());
                pst.setString(6, newUser.getEmail());
                return pst.executeUpdate() > 0;
            }
        }

        List<User> users = getAllUsersFromFile();
        users.add(newUser);
        saveUsersToFile(users);
        return true;
    }

    public User findByUsername(String username) throws SQLException {
        for (User u : getAllUsers()) {
            if (u.getUsername().equalsIgnoreCase(username.trim())) {
                return u;
            }
        }
        return null;
    }

    public List<User> getAllUsers() throws SQLException {
        if (DBConnection.isJdbcAvailable()) {
            return getAllUsersFromJdbc();
        }
        return getAllUsersFromFile();
    }

    public static String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private List<User> getAllUsersFromJdbc() throws SQLException {
        List<User> users = new ArrayList<>();
        String query = "SELECT username, password_hash, role, full_name, phone, email FROM users ORDER BY username";
        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(query)) {
            while (rs.next()) {
                users.add(new User(
                    rs.getString("username"),
                    rs.getString("password_hash"),
                    rs.getString("role"),
                    rs.getString("full_name"),
                    rs.getString("phone"),
                    rs.getString("email")
                ));
            }
        }
        return users;
    }

    private void ensureLocalSeeded() {
        File file = new File(USER_DB_FILE);
        if (file.exists()) {
            return;
        }
        List<User> defaults = new ArrayList<>();
        defaults.add(new User(
            "admin",
            hashPassword("admin123"),
            User.ROLE_ADMIN,
            "System Administrator",
            "9000000001",
            "admin@swiftbus.local"
        ));
        defaults.add(new User(
            "user",
            hashPassword("user123"),
            User.ROLE_USER,
            "Demo Passenger",
            "9876543210",
            "user@swiftbus.local"
        ));
        saveUsersToFile(defaults);
    }

    private List<User> getAllUsersFromFile() {
        ensureLocalSeeded();
        List<User> list = new ArrayList<>();
        File file = new File(USER_DB_FILE);
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\|", -1);
                if (parts.length >= 6) {
                    list.add(new User(parts[0], parts[1], parts[2], parts[3], parts[4], parts[5]));
                }
            }
        } catch (IOException e) {
            System.out.println("Error reading user database: " + e.getMessage());
        }
        return list;
    }

    private void saveUsersToFile(List<User> users) {
        File file = new File(USER_DB_FILE);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (PrintWriter pw = new PrintWriter(new FileWriter(file))) {
            for (User u : users) {
                pw.println(
                    sanitize(u.getUsername()) + "|" +
                    sanitize(u.getPasswordHash()) + "|" +
                    sanitize(u.getRole()) + "|" +
                    sanitize(u.getFullName()) + "|" +
                    sanitize(u.getPhone()) + "|" +
                    sanitize(u.getEmail())
                );
            }
        } catch (IOException e) {
            System.out.println("Error saving user database: " + e.getMessage());
        }
    }

    private String sanitize(String value) {
        return value == null ? "" : value.replace("|", "/").trim();
    }
}
