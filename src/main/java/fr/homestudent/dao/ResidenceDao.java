package fr.homestudent.dao;

import fr.homestudent.model.Building;
import fr.homestudent.model.BuildingOccupancy;
import fr.homestudent.model.Announcement;
import fr.homestudent.model.Incident;
import fr.homestudent.model.IncidentCategoryCount;
import fr.homestudent.model.ManagerStats;
import fr.homestudent.model.PaymentSummary;
import fr.homestudent.model.Reservation;
import fr.homestudent.model.Room;
import fr.homestudent.model.StudentSummary;
import fr.homestudent.model.Technician;
import fr.homestudent.model.Visitor;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public interface ResidenceDao {
    ManagerStats loadManagerStats() throws SQLException;

    List<BuildingOccupancy> loadOccupancyByBuilding() throws SQLException;

    List<IncidentCategoryCount> loadIncidentsByCategory() throws SQLException;

    List<Building> findBuildings() throws SQLException;

    List<Building> findAllBuildings() throws SQLException;

    void saveBuilding(Building building) throws SQLException;

    List<Room> findRooms() throws SQLException;

    List<Room> findAvailableRooms(LocalDate startDate, LocalDate endDate) throws SQLException;

    void saveRoom(Room room) throws SQLException;

    void deleteRoom(long roomId) throws SQLException;

    List<Reservation> findReservations() throws SQLException;

    List<Reservation> findStudentReservations(long userId) throws SQLException;

    void updateReservationStatus(long reservationId, String status, String reason) throws SQLException;

    void cancelStudentReservation(long userId, long reservationId) throws SQLException;

    void createReservation(long userId, long roomId, LocalDate startDate, LocalDate endDate)
            throws SQLException;

    List<Incident> findIncidents() throws SQLException;

    List<Incident> findStudentIncidents(long userId) throws SQLException;

    void updateIncidentStatus(long incidentId, String status) throws SQLException;

    List<Technician> findTechnicians() throws SQLException;

    List<Technician> findAllTechnicians() throws SQLException;

    void saveTechnician(String firstName, String lastName, String specialty) throws SQLException;

    void setTechnicianActive(long technicianId, boolean active) throws SQLException;

    void assignIncident(long incidentId, long technicianId) throws SQLException;

    void addIncidentComment(long incidentId, long userId, String comment) throws SQLException;

    void createIncident(long userId, String category, String description) throws SQLException;

    List<StudentSummary> findStudents() throws SQLException;

    void setStudentApproval(long userId, String status) throws SQLException;

    void setStudentActive(long userId, boolean active) throws SQLException;

    List<PaymentSummary> findPayments(long userId) throws SQLException;

    List<PaymentSummary> findAllPayments() throws SQLException;

    void recordPayment(long paymentId, java.math.BigDecimal totalPaid) throws SQLException;

    List<Announcement> findAnnouncements(boolean publishedOnly) throws SQLException;

    void saveAnnouncement(long userId, String title, String content, boolean publish) throws SQLException;

    List<Visitor> findVisitors() throws SQLException;

    List<Visitor> findStudentVisitors(long userId) throws SQLException;

    void createVisitor(long userId, String name, String reason) throws SQLException;

    void checkOutVisitor(long userId, long visitorId) throws SQLException;

    void checkOutVisitorByManager(long visitorId) throws SQLException;
}
