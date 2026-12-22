public class bus {
    private int busno;
    private boolean ac;
    private int capacity;
    private String driverName;
    private String fromLocation;
    private String toLocation;
    private String duration;
    private int fare;

    public bus(int busno, boolean ac, int capacity) {
        this(busno, ac, capacity, "Unassigned", "Origin", "Destination", "N/A", ac ? 750 : 500);
    }

    public bus(int busno, boolean ac, int capacity, String driverName, String fromLocation, String toLocation, String duration) {
        this(busno, ac, capacity, driverName, fromLocation, toLocation, duration, ac ? 750 : 500);
    }

    public bus(int busno, boolean ac, int capacity, String driverName, String fromLocation, String toLocation, String duration, int fare) {
        this.busno = busno;
        this.ac = ac;
        this.capacity = capacity;
        this.driverName = driverName;
        this.fromLocation = fromLocation;
        this.toLocation = toLocation;
        this.duration = duration;
        this.fare = fare;
    }

    public int getBusNo() {
        return busno;
    }

    public boolean isAc() {
        return ac;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int cap) {
        this.capacity = cap;
    }

    public String getDriverName() {
        return driverName;
    }

    public void setDriverName(String driverName) {
        this.driverName = driverName;
    }

    public String getFromLocation() {
        return fromLocation;
    }

    public void setFromLocation(String fromLocation) {
        this.fromLocation = fromLocation;
    }

    public String getToLocation() {
        return toLocation;
    }

    public void setToLocation(String toLocation) {
        this.toLocation = toLocation;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public int getFare() {
        return fare;
    }

    public void setFare(int fare) {
        this.fare = fare;
    }

    public void displayBusInfo() {
        System.out.printf(
            "Bus No: %-3d | AC: %-3s | Seats: %-3d | Fare: Rs.%-4d | Driver: %-14s | Route: %s -> %s (%s)%n",
            busno,
            ac ? "Yes" : "No",
            capacity,
            fare,
            driverName,
            fromLocation,
            toLocation,
            duration
        );
    }
}
