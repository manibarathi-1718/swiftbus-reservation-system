import java.text.SimpleDateFormat;
import java.util.Date;

public class Booking {
    private String bookingNumber;
    private Passenger passenger;
    private int busNo;
    private int seatNo;
    private Date date;
    private String bookedBy;

    public Booking(String bookingNumber, Passenger passenger, int busNo, int seatNo, Date date) {
        this(bookingNumber, passenger, busNo, seatNo, date, "guest");
    }

    public Booking(String bookingNumber, Passenger passenger, int busNo, int seatNo, Date date, String bookedBy) {
        this.bookingNumber = bookingNumber;
        this.passenger = passenger;
        this.busNo = busNo;
        this.seatNo = seatNo;
        this.date = date;
        this.bookedBy = (bookedBy == null || bookedBy.isEmpty()) ? "guest" : bookedBy;
    }

    public String getBookingNumber() {
        return bookingNumber;
    }

    public Passenger getPassenger() {
        return passenger;
    }

    public String getPassengerName() {
        return passenger.getName();
    }

    public int getBusNo() {
        return busNo;
    }

    public int getSeatNo() {
        return seatNo;
    }

    public Date getDate() {
        return date;
    }

    public String getBookedBy() {
        return bookedBy;
    }

    public String getFormattedDate() {
        return new SimpleDateFormat("dd/MM/yyyy").format(date);
    }

    public void displayBookingInfo(bus busInfo) {
        String route = (busInfo != null)
            ? busInfo.getFromLocation() + " -> " + busInfo.getToLocation() + " (" + busInfo.getDuration() + "), Driver: " + busInfo.getDriverName()
            : "Bus #" + busNo;
        System.out.printf(
            "Booking #: %s | Date: %s | Bus: %d | Seat: %d | Passenger: %s | %s%n",
            bookingNumber,
            getFormattedDate(),
            busNo,
            seatNo,
            passenger,
            route
        );
    }
}
