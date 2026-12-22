import java.util.Scanner;
import java.util.regex.Pattern;

public class Passenger {
    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
        Pattern.compile("^[0-9+\\-\\s]{7,15}$");

    private String name;
    private int age;
    private String gender;
    private String phone;
    private String email;

    public Passenger(String name, int age, String gender, String phone, String email) {
        this.name = name;
        this.age = age;
        this.gender = gender;
        this.phone = phone;
        this.email = email;
    }

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    public String getGender() {
        return gender;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPhone(String phone) {
        return phone != null && PHONE_PATTERN.matcher(phone.trim()).matches();
    }

    public static Passenger readFromScanner(Scanner sc) {
        String name = readNonEmptyLine(sc, "Enter Passenger Name: ");
        int age = readAge(sc);
        String gender = readGender(sc);
        String phone = readPhone(sc);
        String email = readEmail(sc);
        return new Passenger(name, age, gender, phone, email);
    }

    private static String readNonEmptyLine(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!sc.hasNextLine()) {
                throw new IllegalStateException("Input stream closed.");
            }
            String value = sc.nextLine().trim();
            if (!value.isEmpty() && !value.contains("|")) {
                return value;
            }
            System.out.println("Invalid input. Value cannot be empty or contain '|'.");
        }
    }

    private static int readAge(Scanner sc) {
        while (true) {
            System.out.print("Enter Age (1-120): ");
            if (!sc.hasNextLine()) {
                throw new IllegalStateException("Input stream closed.");
            }
            String input = sc.nextLine().trim();
            try {
                int age = Integer.parseInt(input);
                if (age >= 1 && age <= 120) {
                    return age;
                }
                System.out.println("Age must be between 1 and 120.");
            } catch (NumberFormatException e) {
                System.out.println("Invalid number. Please enter a valid age.");
            }
        }
    }

    private static String readGender(Scanner sc) {
        while (true) {
            System.out.print("Enter Gender (M/F/Other): ");
            if (!sc.hasNextLine()) {
                throw new IllegalStateException("Input stream closed.");
            }
            String input = sc.nextLine().trim();
            if (input.equalsIgnoreCase("M") || input.equalsIgnoreCase("Male")) {
                return "Male";
            }
            if (input.equalsIgnoreCase("F") || input.equalsIgnoreCase("Female")) {
                return "Female";
            }
            if (input.equalsIgnoreCase("O") || input.equalsIgnoreCase("Other")) {
                return "Other";
            }
            System.out.println("Invalid gender. Please enter M, F, or Other.");
        }
    }

    private static String readPhone(Scanner sc) {
        while (true) {
            System.out.print("Enter Phone Number: ");
            if (!sc.hasNextLine()) {
                throw new IllegalStateException("Input stream closed.");
            }
            String input = sc.nextLine().trim();
            if (isValidPhone(input)) {
                return input;
            }
            System.out.println("Invalid phone number. Enter 7-15 digits.");
        }
    }

    private static String readEmail(Scanner sc) {
        while (true) {
            System.out.print("Enter Email Address: ");
            if (!sc.hasNextLine()) {
                throw new IllegalStateException("Input stream closed.");
            }
            String input = sc.nextLine().trim();
            if (isValidEmail(input)) {
                return input;
            }
            System.out.println("Invalid email format (example: user@example.com).");
        }
    }

    @Override
    public String toString() {
        return name + " (Age: " + age + ", " + gender + ", Phone: " + phone + ", Email: " + email + ")";
    }
}
