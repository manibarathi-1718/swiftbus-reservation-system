import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;

public class EmailService {
    private static final String EMAIL_LOG_DIR = "data" + File.separator + "emails";

    public static String sendBookingConfirmation(Booking booking, bus busInfo) {
        String subject = "Bus Ticket Confirmed - " + booking.getBookingNumber();
        String body = buildBookingBody(booking, busInfo);
        dispatch(booking.getPassenger().getEmail(), subject, body, booking.getBookingNumber() + "_confirmed.txt");
        return body;
    }

    public static String sendCancellationConfirmation(Booking booking, bus busInfo) {
        String subject = "Bus Ticket Cancelled - " + booking.getBookingNumber();
        String body = buildCancellationBody(booking, busInfo);
        dispatch(booking.getPassenger().getEmail(), subject, body, booking.getBookingNumber() + "_cancelled.txt");
        return body;
    }

    private static String buildBookingBody(Booking booking, bus busInfo) {
        Passenger p = booking.getPassenger();
        String route = busInfo != null ? busInfo.getFromLocation() + " -> " + busInfo.getToLocation() : "N/A";
        String duration = busInfo != null ? busInfo.getDuration() : "N/A";
        String driver = busInfo != null ? busInfo.getDriverName() : "N/A";
        String acType = busInfo != null ? (busInfo.isAc() ? "AC" : "Non-AC") : "N/A";
        String fareText = busInfo != null ? ("Rs. " + busInfo.getFare()) : "N/A";

        return String.join(System.lineSeparator(),
            "Hello " + p.getName() + ",",
            "",
            "Your bus reservation is CONFIRMED. Ticket details:",
            "  Booking Number : " + booking.getBookingNumber(),
            "  Travel Date    : " + booking.getFormattedDate(),
            "  Bus No         : " + booking.getBusNo() + " (" + acType + ")",
            "  Seat Number    : " + booking.getSeatNo(),
            "  Route          : " + route,
            "  Duration       : " + duration,
            "  Ticket Fare    : " + fareText,
            "  Driver Name    : " + driver,
            "  Passenger      : " + p.getName() + " (" + p.getAge() + ", " + p.getGender() + ")",
            "  Phone          : " + p.getPhone(),
            "",
            "Thank you for travelling with us!"
        );
    }

    private static String buildCancellationBody(Booking booking, bus busInfo) {
        Passenger p = booking.getPassenger();
        String route = busInfo != null ? busInfo.getFromLocation() + " -> " + busInfo.getToLocation() : "N/A";

        return String.join(System.lineSeparator(),
            "Hello " + p.getName() + ",",
            "",
            "Your bus reservation has been CANCELLED:",
            "  Booking Number : " + booking.getBookingNumber(),
            "  Travel Date    : " + booking.getFormattedDate(),
            "  Bus No         : " + booking.getBusNo(),
            "  Seat Number    : " + booking.getSeatNo(),
            "  Route          : " + route,
            "",
            "Your seat has been released. We hope to serve you again soon."
        );
    }

    private static void dispatch(String toEmail, String subject, String body, String fileName) {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        System.out.println("\n--- Confirmation Email Sent ---");
        System.out.println("To      : " + toEmail);
        System.out.println("Subject : " + subject);
        System.out.println("Sent At : " + timestamp);
        System.out.println(body);
        System.out.println("-------------------------------");

        File dir = new File(EMAIL_LOG_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File outFile = new File(dir, fileName);
        try (PrintWriter pw = new PrintWriter(new FileWriter(outFile))) {
            pw.println("To: " + toEmail);
            pw.println("Subject: " + subject);
            pw.println("Date: " + timestamp);
            pw.println();
            pw.println(body);
            System.out.println("Email receipt saved to: " + outFile.getPath());
        } catch (IOException e) {
            System.out.println("Warning: Could not archive email receipt (" + e.getMessage() + ")");
        }
    }
}
