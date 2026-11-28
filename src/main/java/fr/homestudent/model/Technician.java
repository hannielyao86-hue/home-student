package fr.homestudent.model;

public record Technician(long id, String fullName, String specialty, boolean active) {
    public Technician(long id, String fullName, String specialty) {
        this(id, fullName, specialty, true);
    }

    @Override
    public String toString() {
        return fullName + " — " + specialty;
    }
}
