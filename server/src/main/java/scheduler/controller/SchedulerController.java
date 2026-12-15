package scheduler.controller;

import jakarta.servlet.http.HttpSession;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import scheduler.model.User;
import scheduler.model.Vaccine;
import scheduler.service.SchedulerService;
import scheduler.service.SchedulerService.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
public class SchedulerController {
    private final SchedulerService service;

    public SchedulerController(SchedulerService service) { this.service = service; }

    @ExceptionHandler(Rejected.class)
    ResponseEntity<String> error(Rejected ex) {
        HttpStatus status = switch (ex.failure) {
            case INVALID -> BAD_REQUEST;
            case UNAUTHENTICATED -> UNAUTHORIZED;
            case FORBIDDEN -> FORBIDDEN;
            case CONFLICT -> CONFLICT;
        };
        return ResponseEntity.status(status).body(ex.getMessage());
    }

    @GetMapping("/hello")
    public String hello() { return "Vaccine Scheduler is running!"; }

    @GetMapping("/session")
    public User currentUser(HttpSession session) { return (User) session.getAttribute("user"); }

    @PostMapping(value={"/register", "/login"}, consumes="application/json")
    public User authenticate(@RequestBody Credentials input, jakarta.servlet.http.HttpServletRequest request)
            throws SQLException {
        boolean register = request.getServletPath().equals("/api/register");
        User user = service.authenticate(input, register);
        request.getSession().invalidate();
        request.getSession().setAttribute("user", user);
        return user;
    }

    @PostMapping(value="/logout", consumes="application/json")
    public void logout(HttpSession session) { session.invalidate(); }

    @GetMapping("/vaccines")
    public List<Vaccine> vaccines() throws SQLException {
        return service.vaccines();
    }

    @PostMapping("/vaccines")
    public void addDoses(@RequestBody Vaccine vaccine, HttpSession session) throws SQLException {
        service.addDoses(vaccine, currentUser(session));
    }

    @GetMapping("/availability")
    public List<String> availability(@RequestParam LocalDate date, HttpSession session) throws SQLException {
        return service.availability(date, currentUser(session));
    }

    @PostMapping("/availability")
    public void upload(@RequestBody Booking slot, HttpSession session) throws SQLException {
        service.upload(slot, currentUser(session));
    }

    @GetMapping("/appointments")
    public List<Appointment> appointments(HttpSession session) throws SQLException {
        return service.appointments(currentUser(session));
    }

    @PostMapping("/appointments")
    public void reserve(@RequestBody Booking booking, HttpSession session) throws SQLException {
        service.reserve(booking, currentUser(session));
    }
}
