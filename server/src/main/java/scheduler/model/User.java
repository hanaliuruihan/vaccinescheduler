package scheduler.model;

public sealed interface User permits Patient, Caregiver {
    String username();
    String getRole();
}
