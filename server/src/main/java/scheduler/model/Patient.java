package scheduler.model;

public record Patient(String username) implements User {
    @Override
    public String getRole() { return "patient"; }
}
