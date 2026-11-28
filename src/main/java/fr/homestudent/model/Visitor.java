package fr.homestudent.model;

import java.time.LocalDateTime;

public record Visitor(long id, String studentName, String visitorName, String reason,
                      LocalDateTime enteredAt, LocalDateTime exitedAt) {
}
