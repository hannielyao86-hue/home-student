package fr.homestudent.model;

import java.time.LocalDate;

public record Reservation(long id, String studentName, String studentEmail, String building,
                          String roomNumber, LocalDate startDate, LocalDate endDate,
                          int occupants, String status, String rejectionReason) {
}
