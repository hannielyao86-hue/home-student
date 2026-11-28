package fr.homestudent.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PaymentSummary(long id, String studentName, String period,
                             BigDecimal expectedAmount, BigDecimal paidAmount,
                             LocalDate dueDate, String status) {
}
