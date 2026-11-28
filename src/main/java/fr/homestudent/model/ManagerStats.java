package fr.homestudent.model;

public record ManagerStats(long freeRooms, long occupiedRooms, long maintenanceRooms,
                           long pendingReservations, long openIncidents, double occupancyRate) {
}
