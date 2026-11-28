package fr.homestudent.model;

public record Building(long id, String name, String address, int floors, boolean active) {
    public Building(long id, String name) {
        this(id, name, "", 1, true);
    }

    @Override
    public String toString() {
        return name;
    }
}
