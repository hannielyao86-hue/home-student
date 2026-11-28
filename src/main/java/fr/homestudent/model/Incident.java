package fr.homestudent.model;

import java.time.LocalDateTime;

public record Incident(long id, String studentName, String building, String roomNumber,
                       String category, String description, String priority, String status,
                       LocalDateTime createdAt, String technicianName) {
}
