package scheduler.service;

import java.security.MessageDigest;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import scheduler.db.ConnectionManager;
import scheduler.model.*;
import scheduler.util.Util;
import static scheduler.db.ConnectionManager.*;
import static scheduler.service.SchedulerService.Failure.*;

public class SchedulerService {
    private final ConnectionManager db;

    public SchedulerService(ConnectionManager db) { this.db = db; }

    public enum Failure { INVALID, UNAUTHENTICATED, FORBIDDEN, CONFLICT }

    public static class Rejected extends RuntimeException {
        public final Failure failure;

        Rejected(Failure failure, String message) {
            super(message);
            this.failure = failure;
        }
    }

    private static void check(boolean valid, Failure failure, String message) {
        if (!valid) throw new Rejected(failure, message);
    }

    private static void require(User user, String role) {
        check(user != null, UNAUTHENTICATED, "Please login first");
        check(role == null || role.equals(user.getRole()), FORBIDDEN, "Please login as a " + role);
    }

    public record Credentials(String username, String role, String password) {}
    public record Booking(LocalDate date, String vaccine) {}
    public record Appointment(int id, String date, String vaccine, String contact) {}

    public User authenticate(Credentials input, boolean register) throws SQLException {
        check("patient".equals(input.role()) || "caregiver".equals(input.role()), INVALID, "Choose a role.");
        String table = input.role().equals("patient") ? "Patients" : "Caregivers";
        String name = input.username(), password = input.password();
        check(name != null && name.matches("\\S{1,255}") && password != null && !password.isBlank(),
                INVALID, "Enter a username without spaces and a password.");
        try (var con = db.open()) {
            if (register) {
                check(password.matches("(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[!@#?])\\S{8,}"),
                        INVALID, "Check the password requirements.");
                byte[] salt = Util.generateSalt();
                int count = update(con, "INSERT OR IGNORE INTO " + table + " (Username,Salt,Hash) VALUES (?,?,?)",
                        name, salt, Util.generateHash(password, salt));
                check(count == 1, CONFLICT, "That username is already taken for this role.");
            } else {
                var matches = query(con, "SELECT Salt, Hash FROM " + table + " WHERE Username=?",
                        row -> MessageDigest.isEqual(row.getBytes(2), Util.generateHash(password, row.getBytes(1))), name);
                check(matches.contains(true), UNAUTHENTICATED, "Check your username, password and role.");
            }
        }
        return input.role().equals("patient") ? new Patient(name) : new Caregiver(name);
    }

    public List<Vaccine> vaccines() throws SQLException {
        try (var con = db.open()) {
            return query(con, "SELECT Name,Doses FROM Vaccines ORDER BY Name",
                    row -> new Vaccine(row.getString(1), row.getInt(2)));
        }
    }

    public void addDoses(Vaccine vaccine, User user) throws SQLException {
        require(user, "caregiver");
        check(vaccine.name() != null && !vaccine.name().isBlank() && vaccine.doses() > 0,
                INVALID, "Enter a vaccine and a positive number of doses.");
        try (var con = db.open()) {
            int count = update(con, """
                    INSERT INTO Vaccines(Name,Doses) VALUES(?,?)
                    ON CONFLICT(Name) DO UPDATE SET Doses=Doses+excluded.Doses
                    WHERE Doses+excluded.Doses <= 2147483647
                    """, vaccine.name().strip(), vaccine.doses());
            check(count == 1, CONFLICT, "Dose limit exceeded.");
        }
    }

    public List<String> availability(LocalDate date, User user) throws SQLException {
        require(user, null);
        try (var con = db.open()) {
            return query(con, "SELECT Username FROM Availabilities WHERE Time=? ORDER BY Username",
                    row -> row.getString(1), date.toString());
        }
    }

    public void upload(Booking slot, User user) throws SQLException {
        require(user, "caregiver");
        check(slot.date() != null, INVALID, "Choose a date.");
        String date = slot.date().toString();
        try (var con = db.open()) {
            int count = update(con, """
                    INSERT OR IGNORE INTO Availabilities(Time,Username)
                    SELECT ?,? WHERE NOT EXISTS (SELECT 1 FROM Appointment WHERE Time=? AND CName=?)
                    """, date, user.username(), date, user.username());
            check(count == 1, CONFLICT, "You already have a slot or appointment that day.");
        }
    }

    public List<Appointment> appointments(User user) throws SQLException {
        require(user, null);
        boolean patient = user instanceof Patient;
        try (var con = db.open()) {
            return query(con, "SELECT ApptID,Time,VName,CName,PName FROM Appointment WHERE "
                    + (patient ? "PName" : "CName") + "=? ORDER BY Time,ApptID",
                    row -> new Appointment(row.getInt(1), row.getString(2), row.getString(3),
                            row.getString(patient ? 4 : 5)), user.username());
        }
    }

    public Appointment reserve(Booking booking, User user) throws SQLException {
        require(user, "patient");
        check(booking.date() != null && booking.vaccine() != null, INVALID, "Choose a date and vaccine.");
        String date = booking.date().toString();
        try (var con = db.open()) {
            con.setAutoCommit(false);
            try {
                var names = query(con, "SELECT Username FROM Availabilities WHERE Time=? ORDER BY Username LIMIT 1",
                        row -> row.getString(1), date);
                check(!names.isEmpty(), CONFLICT, "No caregiver available on that date.");
                int count = update(con, "UPDATE Vaccines SET Doses=Doses-1 WHERE Name=? AND Doses>0", booking.vaccine());
                check(count == 1, CONFLICT, "No doses available for that vaccine.");
                update(con, "DELETE FROM Availabilities WHERE Time=? AND Username=?", date, names.getFirst());
                var ids = query(con, """
                        INSERT INTO Appointment(PName,CName,VName,Time,ApptID)
                        SELECT ?,?,?,?,COALESCE(MAX(ApptID),0)+1 FROM Appointment
                        RETURNING ApptID
                        """, row -> row.getInt(1), user.username(), names.getFirst(), booking.vaccine(), date);
                con.commit();
                return new Appointment(ids.getFirst(), date, booking.vaccine(), names.getFirst());
            } catch (SQLException | RuntimeException ex) {
                con.rollback();
                throw ex;
            }
        }
    }
}
