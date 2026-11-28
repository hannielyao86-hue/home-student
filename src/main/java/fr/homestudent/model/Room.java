package fr.homestudent.model;

import java.math.BigDecimal;

public record Room(long id, long buildingId, String building, String number, int floor,
                   String type, int capacity, BigDecimal monthlyPrice, String status,
                   String description) {
}
