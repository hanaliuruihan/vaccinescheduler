package scheduler;

import java.io.*;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import scheduler.db.ConnectionManager;
import scheduler.model.User;
import scheduler.model.Vaccine;
import scheduler.service.SchedulerService;
import scheduler.service.SchedulerService.*;

public class Scheduler {
    public static void main(String[] args) throws IOException, SQLException {
        Path file = Path.of(System.getProperty("scheduler.db", "vaccinescheduler.db"));
        run(new SchedulerService(new ConnectionManager(file)), System.in, System.out);
    }

    static void run(SchedulerService service, InputStream input, PrintStream out) throws IOException {
        User user = null;
        out.println();
        out.println("Welcome to the COVID-19 Vaccine Reservation Scheduling Application!");
        out.println("*** Please enter one of the following commands ***");
        out.println("> create_patient <username> <password>");
        out.println("> create_caregiver <username> <password>");
        out.println("> login_patient <username> <password>");
        out.println("> login_caregiver <username> <password>");
        out.println("> search_caregiver_schedule <date>");
        out.println("> reserve <date> <vaccine>");
        out.println("> upload_availability <date>");
        out.println("> add_doses <vaccine> <number>");
        out.println("> show_appointments");
        out.println("> logout");
        out.println("> quit");
        out.println();

        var reader = new BufferedReader(new InputStreamReader(input));
        while (true) {
            out.print("> ");
            String line = reader.readLine();
            if (line == null) return;
            String[] tokens = line.strip().split("\\s+");
            String command = tokens[0];
            try {
                switch (command) {
                    case "create_patient", "create_caregiver", "login_patient", "login_caregiver" -> {
                        expect(tokens, 3);
                        boolean register = command.startsWith("create_");
                        if (!register && user != null) {
                            out.println("User already logged in.");
                            continue;
                        }
                        String role = command.substring(command.indexOf('_') + 1);
                        User account = service.authenticate(new Credentials(tokens[1], role, tokens[2]), register);
                        if (!register) user = account;
                        out.println((register ? "Created user " : "Logged in as: ") + account.username());
                    }
                    case "search_caregiver_schedule" -> {
                        expect(tokens, 2);
                        service.availability(LocalDate.parse(tokens[1]), user).forEach(out::println);
                        for (Vaccine v : service.vaccines()) out.println(v.name() + " " + v.doses());
                    }
                    case "upload_availability" -> {
                        expect(tokens, 2);
                        service.upload(new Booking(LocalDate.parse(tokens[1]), null), user);
                        out.println("Availability uploaded!");
                    }
                    case "add_doses" -> {
                        expect(tokens, 3);
                        service.addDoses(new Vaccine(tokens[1], Integer.parseInt(tokens[2])), user);
                        out.println("Doses updated!");
                    }
                    case "reserve" -> {
                        expect(tokens, 3);
                        var appointment = service.reserve(new Booking(LocalDate.parse(tokens[1]), tokens[2]), user);
                        out.println("Appointment ID " + appointment.id() + ", Caregiver username " + appointment.contact());
                    }
                    case "show_appointments" -> {
                        expect(tokens, 1);
                        for (var a : service.appointments(user)) {
                            out.println(a.id() + " " + a.vaccine() + " " + a.date() + " " + a.contact());
                        }
                    }
                    case "logout" -> {
                        expect(tokens, 1);
                        out.println(user == null ? "Please login first" : "Successfully logged out");
                        user = null;
                    }
                    case "quit" -> {
                        out.println("Bye!");
                        return;
                    }
                    default -> out.println("Invalid operation name!");
                }
            } catch (Rejected e) {
                out.println(e.getMessage());
            } catch (IllegalArgumentException | DateTimeParseException | SQLException e) {
                out.println("Please try again");
            }
        }
    }

    private static void expect(String[] tokens, int count) {
        if (tokens.length != count) throw new IllegalArgumentException();
    }
}

