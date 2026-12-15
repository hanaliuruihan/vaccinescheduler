package scheduler.model;

public record Caregiver(String username) implements User {
    @Override
    public String getRole() { return "caregiver"; }
}
