import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DBConnection {
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/bus_reservation";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";
    private static final String CONFIG_FILE = "db.properties";

    private static boolean jdbcChecked = false;
    private static boolean jdbcAvailable = false;

    public static Connection getConnection() throws SQLException {
        Properties props = loadConfig();
        String url = props.getProperty("db.url", DEFAULT_URL);
        String user = props.getProperty("db.user", DEFAULT_USER);
        String password = props.getProperty("db.password", DEFAULT_PASSWORD);
        return DriverManager.getConnection(url, user, password);
    }

    public static boolean isJdbcAvailable() {
        if (jdbcChecked) {
            return jdbcAvailable;
        }
        jdbcChecked = true;
        File config = new File(CONFIG_FILE);
        if (!config.exists()) {
            jdbcAvailable = false;
            return false;
        }
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            try (Connection con = getConnection()) {
                jdbcAvailable = (con != null && !con.isClosed());
            }
        } catch (ClassNotFoundException | SQLException e) {
            jdbcAvailable = false;
        }
        return jdbcAvailable;
    }

    public static String getStorageModeLabel() {
        return isJdbcAvailable()
            ? "MySQL JDBC Database"
            : "Local Persistent File DB (data/buses.db & data/bookings.db)";
    }

    private static Properties loadConfig() {
        Properties props = new Properties();
        File file = new File(CONFIG_FILE);
        if (file.exists()) {
            try (FileInputStream fis = new FileInputStream(file)) {
                props.load(fis);
            } catch (IOException ignored) {
                // Fall back to defaults
            }
        }
        return props;
    }
}
