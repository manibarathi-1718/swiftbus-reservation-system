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
import java.util.ArrayList;
import java.util.List;

public class BusDAO {
    private static final String BUS_DB_FILE = "data" + File.separator + "buses.db";
    private static boolean fareColumnChecked = false;

    public BusDAO() {
        if (!DBConnection.isJdbcAvailable()) {
            ensureLocalSeeded();
        }
    }

    public List<bus> getAllBuses() throws SQLException {
        if (DBConnection.isJdbcAvailable()) {
            return getAllBusesFromJdbc();
        }
        return getAllBusesFromFile();
    }

    public List<bus> searchBuses(String fromQuery, String toQuery) throws SQLException {
        String fromFilter = fromQuery == null ? "" : fromQuery.trim().toLowerCase();
        String toFilter = toQuery == null ? "" : toQuery.trim().toLowerCase();
        List<bus> matches = new ArrayList<>();
        for (bus b : getAllBuses()) {
            boolean matchesFrom = fromFilter.isEmpty() || b.getFromLocation().toLowerCase().contains(fromFilter);
            boolean matchesTo = toFilter.isEmpty() || b.getToLocation().toLowerCase().contains(toFilter);
            if (matchesFrom && matchesTo) {
                matches.add(b);
            }
        }
        return matches;
    }

    public bus getBusByNo(int busNo) throws SQLException {
        for (bus b : getAllBuses()) {
            if (b.getBusNo() == busNo) {
                return b;
            }
        }
        return null;
    }

    public boolean addBus(bus newBus) throws SQLException {
        if (getBusByNo(newBus.getBusNo()) != null) {
            return false;
        }
        if (DBConnection.isJdbcAvailable()) {
            ensureFareColumn();
            String query = "INSERT INTO buses (bus_no, ac, capacity, driver_name, from_location, to_location, duration, fare) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection con = DBConnection.getConnection();
                 PreparedStatement pst = con.prepareStatement(query)) {
                pst.setInt(1, newBus.getBusNo());
                pst.setBoolean(2, newBus.isAc());
                pst.setInt(3, newBus.getCapacity());
                pst.setString(4, newBus.getDriverName());
                pst.setString(5, newBus.getFromLocation());
                pst.setString(6, newBus.getToLocation());
                pst.setString(7, newBus.getDuration());
                pst.setInt(8, newBus.getFare());
                return pst.executeUpdate() > 0;
            }
        }

        List<bus> buses = getAllBusesFromFile();
        buses.add(newBus);
        saveBusesToFile(buses);
        return true;
    }

    public int getCapacity(int busNo) throws SQLException {
        bus found = getBusByNo(busNo);
        return found != null ? found.getCapacity() : 0;
    }

    public void displayBusInfo() throws SQLException {
        displayBusList(getAllBuses(), "AVAILABLE BUSES");
    }

    public void displayBusList(List<bus> buses, String title) {
        if (buses.isEmpty()) {
            System.out.println("No matching buses available.");
            return;
        }
        System.out.println("\n================ " + title + " ================");
        for (bus b : buses) {
            b.displayBusInfo();
        }
        System.out.println("=================================================");
    }

    private void ensureFareColumn() throws SQLException {
        if (fareColumnChecked) {
            return;
        }
        fareColumnChecked = true;
        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SHOW COLUMNS FROM buses LIKE 'fare'")) {
            if (!rs.next()) {
                st.executeUpdate("ALTER TABLE buses ADD COLUMN fare INT NOT NULL DEFAULT 500");
                st.executeUpdate("UPDATE buses SET fare = 750 WHERE bus_no = 1");
                st.executeUpdate("UPDATE buses SET fare = 850 WHERE bus_no = 2");
                st.executeUpdate("UPDATE buses SET fare = 500 WHERE bus_no = 3");
            }
        }
    }

    private List<bus> getAllBusesFromJdbc() throws SQLException {
        ensureFareColumn();
        List<bus> list = new ArrayList<>();
        String query = "SELECT bus_no, ac, capacity, driver_name, from_location, to_location, duration, fare FROM buses ORDER BY bus_no";
        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(query)) {
            while (rs.next()) {
                list.add(new bus(
                    rs.getInt("bus_no"),
                    rs.getBoolean("ac"),
                    rs.getInt("capacity"),
                    rs.getString("driver_name"),
                    rs.getString("from_location"),
                    rs.getString("to_location"),
                    rs.getString("duration"),
                    rs.getInt("fare")
                ));
            }
        }
        return list;
    }

    private void ensureLocalSeeded() {
        File file = new File(BUS_DB_FILE);
        if (file.exists()) {
            return;
        }
        List<bus> defaults = new ArrayList<>();
        defaults.add(new bus(1, true, 12, "Ramesh Kumar", "Chennai", "Bengaluru", "6h 30m", 750));
        defaults.add(new bus(2, true, 20, "Suresh Babu", "Chennai", "Madurai", "8h 00m", 850));
        defaults.add(new bus(3, false, 16, "Karthik Raja", "Coimbatore", "Chennai", "9h 15m", 500));
        saveBusesToFile(defaults);
    }

    private List<bus> getAllBusesFromFile() {
        ensureLocalSeeded();
        List<bus> list = new ArrayList<>();
        File file = new File(BUS_DB_FILE);
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\|", -1);
                if (parts.length >= 7) {
                    boolean isAc = Boolean.parseBoolean(parts[1]);
                    int fare = parts.length >= 8 ? Integer.parseInt(parts[7]) : (isAc ? 750 : 500);
                    list.add(new bus(
                        Integer.parseInt(parts[0]),
                        isAc,
                        Integer.parseInt(parts[2]),
                        parts[3],
                        parts[4],
                        parts[5],
                        parts[6],
                        fare
                    ));
                }
            }
        } catch (IOException | NumberFormatException e) {
            System.out.println("Error reading bus database: " + e.getMessage());
        }
        return list;
    }

    private void saveBusesToFile(List<bus> buses) {
        File file = new File(BUS_DB_FILE);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (PrintWriter pw = new PrintWriter(new FileWriter(file))) {
            for (bus b : buses) {
                pw.println(
                    b.getBusNo() + "|" +
                    b.isAc() + "|" +
                    b.getCapacity() + "|" +
                    sanitize(b.getDriverName()) + "|" +
                    sanitize(b.getFromLocation()) + "|" +
                    sanitize(b.getToLocation()) + "|" +
                    sanitize(b.getDuration()) + "|" +
                    b.getFare()
                );
            }
        } catch (IOException e) {
            System.out.println("Error saving bus database: " + e.getMessage());
        }
    }

    private String sanitize(String value) {
        return value == null ? "" : value.replace("|", "/").trim();
    }
}
