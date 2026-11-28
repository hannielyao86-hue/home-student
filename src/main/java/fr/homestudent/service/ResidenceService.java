package fr.homestudent.service;

import fr.homestudent.dao.ResidenceDao;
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

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public class ResidenceService {
    private static final Set<String> ROOM_TYPES = Set.of("SIMPLE", "DOUBLE", "STUDIO");
    private static final Set<String> ROOM_STATUSES = Set.of("LIBRE", "OCCUPEE", "MAINTENANCE");
    private static final Set<String> INCIDENT_CATEGORIES = Set.of(
            "PLOMBERIE", "ELECTRICITE", "INTERNET", "SECURITE", "NETTOYAGE", "AUTRE");
    private static final Set<String> INCIDENT_STATUSES = Set.of(
            "NOUVEAU", "PRIS_EN_CHARGE", "EN_COURS", "RESOLU", "REJETE");

    private final ResidenceDao dao;

    public ResidenceService(ResidenceDao dao) {
        this.dao = dao;
    }

    public ManagerStats getManagerStats() {
        return call(dao::loadManagerStats, "Les statistiques n'ont pas pu être chargées.");
    }

    public List<BuildingOccupancy> getOccupancyByBuilding() {
        return call(dao::loadOccupancyByBuilding, "L'occupation par bâtiment n'a pas pu être chargée.");
    }

    public List<IncidentCategoryCount> getIncidentsByCategory() {
        return call(dao::loadIncidentsByCategory, "Les incidents par catégorie n'ont pas pu être chargés.");
    }

    public List<Building> getBuildings() {
        return call(dao::findBuildings, "La liste des bâtiments n'a pas pu être chargée.");
    }

    public List<Building> getAllBuildings() {
        return call(dao::findAllBuildings, "La liste des bâtiments n'a pas pu être chargée.");
    }

    public void saveBuilding(Building building) {
        if (building == null || building.name() == null || building.name().isBlank()
                || building.address() == null || building.address().isBlank()
                || building.floors() < 1) {
            throw new IllegalArgumentException("Le nom, l'adresse et un nombre d'étages positif sont obligatoires.");
        }
        call(() -> {
            dao.saveBuilding(building);
            return null;
        }, "Le bâtiment n'a pas pu être enregistré. Vérifiez que son nom est unique.");
    }

    public List<Room> getRooms() {
        return call(dao::findRooms, "Les chambres n'ont pas pu être chargées.");
    }

    public List<Room> getAvailableRooms(LocalDate startDate, LocalDate endDate) {
        validateDates(startDate, endDate);
        return call(() -> dao.findAvailableRooms(startDate, endDate),
                "Les disponibilités n'ont pas pu être chargées.");
    }

    public void saveRoom(Room room) {
        if (room == null || room.buildingId() < 1 || room.number() == null || room.number().isBlank()
                || room.floor() < 0 || !ROOM_TYPES.contains(room.type())
                || room.capacity() < 1 || room.monthlyPrice() == null
                || room.monthlyPrice().compareTo(BigDecimal.ZERO) <= 0
                || (room.status() != null && !ROOM_STATUSES.contains(room.status()))) {
            throw new IllegalArgumentException("Vérifiez le bâtiment, le numéro, le type, "
                    + "l'étage, la capacité et le prix positif de la chambre.");
        }
        call(() -> {
            dao.saveRoom(room);
            return null;
        }, "La chambre n'a pas pu être enregistrée. Vérifiez que le numéro n'est pas déjà utilisé.");
    }

    public void deleteRoom(long roomId) {
        call(() -> {
            dao.deleteRoom(roomId);
            return null;
        }, "La chambre ne peut pas être supprimée. Elle est peut-être occupée ou liée à une réservation.");
    }

    public List<Reservation> getReservations() {
        return call(dao::findReservations, "Les réservations n'ont pas pu être chargées.");
    }

    public List<Reservation> getStudentReservations(long userId) {
        return call(() -> dao.findStudentReservations(userId),
                "Vos réservations n'ont pas pu être chargées.");
    }

    public void acceptReservation(Reservation reservation) {
        requirePending(reservation);
        updateReservation(reservation.id(), "CONFIRMEE", null);
    }

    public void rejectReservation(Reservation reservation, String reason) {
        requirePending(reservation);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Un motif est obligatoire pour refuser une réservation.");
        }
        updateReservation(reservation.id(), "REFUSEE", reason.trim());
    }

    public void cancelReservation(Reservation reservation) {
        if (reservation == null || !(reservation.status().equals("EN_ATTENTE")
                || reservation.status().equals("CONFIRMEE"))) {
            throw new IllegalArgumentException("Cette réservation ne peut plus être annulée.");
        }
        updateReservation(reservation.id(), "ANNULEE", null);
    }

    public void cancelStudentReservation(long userId, long reservationId) {
        call(() -> {
            dao.cancelStudentReservation(userId, reservationId);
            return null;
        }, "Cette réservation ne peut pas être annulée.");
    }

    public void requestReservation(long userId, long roomId, LocalDate startDate, LocalDate endDate) {
        validateDates(startDate, endDate);
        call(() -> {
            dao.createReservation(userId, roomId, startDate, endDate);
            return null;
        }, "La demande n'a pas pu être enregistrée. La chambre a peut-être été réservée entre-temps.");
    }

    public List<Incident> getIncidents() {
        return call(dao::findIncidents, "Les incidents n'ont pas pu être chargés.");
    }

    public List<Incident> getStudentIncidents(long userId) {
        return call(() -> dao.findStudentIncidents(userId), "Vos incidents n'ont pas pu être chargés.");
    }

    public void updateIncidentStatus(long incidentId, String status) {
        if (!INCIDENT_STATUSES.contains(status)) {
            throw new IllegalArgumentException("Le statut d'incident choisi n'est pas valide.");
        }
        call(() -> {
            dao.updateIncidentStatus(incidentId, status);
            return null;
        }, "Le statut de l'incident n'a pas pu être modifié.");
    }

    public List<Technician> getTechnicians() {
        return call(dao::findTechnicians, "La liste des techniciens n'a pas pu être chargée.");
    }

    public List<Technician> getAllTechnicians() {
        return call(dao::findAllTechnicians, "La liste des techniciens n'a pas pu être chargée.");
    }

    public void saveTechnician(String firstName, String lastName, String specialty) {
        if (isBlank(firstName) || isBlank(lastName) || isBlank(specialty)) {
            throw new IllegalArgumentException("Le prénom, le nom et la spécialité sont obligatoires.");
        }
        call(() -> {
            dao.saveTechnician(firstName.trim(), lastName.trim(), specialty.trim());
            return null;
        }, "Le technicien n'a pas pu être enregistré.");
    }

    public void setTechnicianActive(long technicianId, boolean active) {
        call(() -> {
            dao.setTechnicianActive(technicianId, active);
            return null;
        }, "Le statut du technicien n'a pas pu être modifié.");
    }

    public void assignIncident(long incidentId, long technicianId) {
        if (technicianId < 1) {
            throw new IllegalArgumentException("Sélectionnez un technicien valide.");
        }
        call(() -> {
            dao.assignIncident(incidentId, technicianId);
            return null;
        }, "L'incident n'a pas pu être assigné.");
    }

    public void addIncidentComment(long incidentId, long userId, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Le commentaire ne peut pas être vide.");
        }
        call(() -> {
            dao.addIncidentComment(incidentId, userId, comment.trim());
            return null;
        }, "Le commentaire n'a pas pu être ajouté.");
    }

    public void reportIncident(long userId, String category, String description) {
        if (!INCIDENT_CATEGORIES.contains(category) || description == null || description.isBlank()) {
            throw new IllegalArgumentException("Choisissez une catégorie et saisissez une description.");
        }
        call(() -> {
            dao.createIncident(userId, category, description.trim());
            return null;
        }, "Le signalement n'a pas pu être enregistré. Une réservation en cours est requise.");
    }

    public List<StudentSummary> getStudents() {
        return call(dao::findStudents, "La liste des résidents n'a pas pu être chargée.");
    }

    public void approveStudent(long userId) {
        updateStudentApproval(userId, "APPROUVE");
    }

    public void rejectStudent(long userId) {
        updateStudentApproval(userId, "REFUSE");
    }

    private void updateStudentApproval(long userId, String status) {
        call(() -> {
            dao.setStudentApproval(userId, status);
            return null;
        }, "Le statut d'inscription n'a pas pu être modifié.");
    }

    public void setStudentActive(long userId, boolean active) {
        call(() -> {
            dao.setStudentActive(userId, active);
            return null;
        }, "Le statut du compte étudiant n'a pas pu être modifié.");
    }

    public List<PaymentSummary> getStudentPayments(long userId) {
        return call(() -> dao.findPayments(userId), "L'historique des paiements n'a pas pu être chargé.");
    }

    public List<PaymentSummary> getAllPayments() {
        return call(dao::findAllPayments, "La liste des paiements n'a pas pu être chargée.");
    }

    public void recordPayment(long paymentId, BigDecimal totalPaid) {
        if (totalPaid == null || totalPaid.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Le montant payé doit être positif ou nul.");
        }
        call(() -> {
            dao.recordPayment(paymentId, totalPaid);
            return null;
        }, "Le paiement n'a pas pu être enregistré.");
    }

    public List<Announcement> getAnnouncements(boolean publishedOnly) {
        return call(() -> dao.findAnnouncements(publishedOnly),
                "Les annonces n'ont pas pu être chargées.");
    }

    public void saveAnnouncement(long userId, String title, String content, boolean publish) {
        if (isBlank(title) || isBlank(content)) {
            throw new IllegalArgumentException("Le titre et le contenu de l'annonce sont obligatoires.");
        }
        call(() -> {
            dao.saveAnnouncement(userId, title.trim(), content.trim(), publish);
            return null;
        }, "L'annonce n'a pas pu être enregistrée.");
    }

    public List<Visitor> getVisitors() {
        return call(dao::findVisitors, "Le registre des visiteurs n'a pas pu être chargé.");
    }

    public List<Visitor> getStudentVisitors(long userId) {
        return call(() -> dao.findStudentVisitors(userId),
                "Vos visiteurs n'ont pas pu être chargés.");
    }

    public void registerVisitor(long userId, String name, String reason) {
        if (isBlank(name)) {
            throw new IllegalArgumentException("Le nom du visiteur est obligatoire.");
        }
        call(() -> {
            dao.createVisitor(userId, name.trim(), reason == null ? "" : reason.trim());
            return null;
        }, "Le visiteur n'a pas pu être enregistré.");
    }

    public void checkOutVisitor(long userId, long visitorId) {
        call(() -> {
            dao.checkOutVisitor(userId, visitorId);
            return null;
        }, "La sortie du visiteur n'a pas pu être enregistrée.");
    }

    public void checkOutVisitorByManager(long visitorId) {
        call(() -> {
            dao.checkOutVisitorByManager(visitorId);
            return null;
        }, "La sortie du visiteur n'a pas pu être enregistrée.");
    }

    private void updateReservation(long reservationId, String status, String reason) {
        call(() -> {
            dao.updateReservationStatus(reservationId, status, reason);
            return null;
        }, "La réservation n'a pas pu être modifiée. Vérifiez les dates et les disponibilités.");
    }

    private void requirePending(Reservation reservation) {
        if (reservation == null || !reservation.status().equals("EN_ATTENTE")) {
            throw new IllegalArgumentException("Seule une réservation en attente peut être acceptée ou refusée.");
        }
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || !startDate.isBefore(endDate)
                || startDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("La période doit être cohérente et commencer aujourd'hui ou plus tard.");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private <T> T call(SqlOperation<T> operation, String message) {
        try {
            return operation.execute();
        } catch (SQLException exception) {
            throw new ServiceException(message + " Détail : " + exception.getMessage(), exception);
        }
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T execute() throws SQLException;
    }
}
