package fr.homestudent.model;

public record StudentSummary(long id, long userId, String firstName, String lastName, String email,
                            boolean active, String approvalStatus, String roomNumber) {
    public String fullName() {
        return firstName + " " + lastName;
    }
}
