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
import fr.homestudent.util.Database;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MySqlResidenceDao implements ResidenceDao {
    private final Database database;

    public MySqlResidenceDao(Database database) {
        this.database = database;
    }

    @Override
    public ManagerStats loadManagerStats() throws SQLException {
        String sql = """
                SELECT
                    SUM(statut = 'LIBRE') AS libres,
                    SUM(statut = 'OCCUPEE') AS occupees,
                    SUM(statut = 'MAINTENANCE') AS maintenance,
                    (SELECT COUNT(*) FROM reservation WHERE statut = 'EN_ATTENTE') AS attentes,
                    (SELECT COUNT(*) FROM incident WHERE statut IN
                        ('NOUVEAU', 'PRIS_EN_CHARGE', 'EN_COURS')) AS incidents
                FROM chambre
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            result.next();
            long free = result.getLong("libres");
            long occupied = result.getLong("occupees");
            long maintenance = result.getLong("maintenance");
            long total = free + occupied + maintenance;
            double rate = total == 0 ? 0 : occupied * 100.0 / total;
            return new ManagerStats(free, occupied, maintenance,
                    result.getLong("attentes"), result.getLong("incidents"), rate);
        }
    }

    @Override
    public List<BuildingOccupancy> loadOccupancyByBuilding() throws SQLException {
        String sql = """
                SELECT b.nom, COUNT(c.id) AS total,
                       SUM(c.statut = 'OCCUPEE') AS occupees
                FROM batiment b LEFT JOIN chambre c ON c.batiment_id = b.id
                GROUP BY b.id, b.nom ORDER BY b.nom
                """;
        List<BuildingOccupancy> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                values.add(new BuildingOccupancy(result.getString("nom"),
                        result.getLong("occupees"), result.getLong("total")));
            }
        }
        return values;
    }

    @Override
    public List<IncidentCategoryCount> loadIncidentsByCategory() throws SQLException {
        String sql = """
                SELECT categorie, COUNT(*) AS total FROM incident
                WHERE statut IN ('NOUVEAU', 'PRIS_EN_CHARGE', 'EN_COURS')
                GROUP BY categorie ORDER BY total DESC, categorie
                """;
        List<IncidentCategoryCount> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                values.add(new IncidentCategoryCount(result.getString("categorie"),
                        result.getLong("total")));
            }
        }
        return values;
    }

    @Override
    public List<Building> findBuildings() throws SQLException {
        List<Building> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, nom FROM batiment WHERE actif = 1 ORDER BY nom");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                values.add(new Building(result.getLong("id"), result.getString("nom")));
            }
        }
        return values;
    }

    @Override
    public List<Building> findAllBuildings() throws SQLException {
        String sql = "SELECT id, nom, adresse, nombre_etages, actif FROM batiment ORDER BY nom";
        List<Building> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                values.add(new Building(result.getLong("id"), result.getString("nom"),
                        result.getString("adresse"), result.getInt("nombre_etages"),
                        result.getInt("actif") == 1));
            }
        }
        return values;
    }

    @Override
    public void saveBuilding(Building building) throws SQLException {
        if (building.id() == 0) {
            String sql = "INSERT INTO batiment (nom, adresse, nombre_etages) VALUES (?, ?, ?)";
            try (Connection connection = database.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, building.name());
                statement.setString(2, building.address());
                statement.setInt(3, building.floors());
                statement.executeUpdate();
            }
            return;
        }
        String sql = """
                UPDATE batiment SET nom = ?, adresse = ?, nombre_etages = ?, actif = ?
                WHERE id = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, building.name());
            statement.setString(2, building.address());
            statement.setInt(3, building.floors());
            statement.setBoolean(4, building.active());
            statement.setLong(5, building.id());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le bâtiment à modifier n'existe plus.");
            }
        }
    }

    @Override
    public List<Room> findRooms() throws SQLException {
        String sql = """
                SELECT c.id, c.batiment_id, b.nom AS batiment, c.numero, c.etage,
                       c.type_chambre, c.capacite, c.prix_mensuel, c.statut, c.description
                FROM chambre c JOIN batiment b ON b.id = c.batiment_id
                ORDER BY b.nom, c.numero
                """;
        List<Room> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                values.add(mapRoom(result));
            }
        }
        return values;
    }

    @Override
    public List<Room> findAvailableRooms(LocalDate startDate, LocalDate endDate) throws SQLException {
        String sql = """
                SELECT c.id, c.batiment_id, b.nom AS batiment, c.numero, c.etage,
                       c.type_chambre, c.capacite, c.prix_mensuel, c.statut, c.description
                FROM chambre c JOIN batiment b ON b.id = c.batiment_id
                WHERE c.statut <> 'MAINTENANCE'
                  AND NOT EXISTS (
                      SELECT 1 FROM reservation r
                      WHERE r.chambre_id = c.id AND r.statut IN ('EN_ATTENTE', 'CONFIRMEE')
                        AND ? < r.date_fin AND ? > r.date_debut
                  )
                ORDER BY c.prix_mensuel, b.nom, c.numero
                """;
        List<Room> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, Date.valueOf(startDate));
            statement.setDate(2, Date.valueOf(endDate));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    values.add(mapRoom(result));
                }
            }
        }
        return values;
    }

    @Override
    public void saveRoom(Room room) throws SQLException {
        if (room.id() == 0) {
            String sql = """
                    INSERT INTO chambre
                        (batiment_id, numero, etage, type_chambre, capacite, prix_mensuel, statut, description)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (Connection connection = database.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                bindRoom(statement, room);
                statement.executeUpdate();
            }
            return;
        }
        String sql = """
                UPDATE chambre SET batiment_id = ?, numero = ?, etage = ?, type_chambre = ?,
                    capacite = ?, prix_mensuel = ?, statut = ?, description = ?
                WHERE id = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindRoom(statement, room);
            statement.setLong(9, room.id());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("La chambre à modifier n'existe plus.");
            }
        }
    }

    @Override
    public void deleteRoom(long roomId) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM chambre WHERE id = ?")) {
            statement.setLong(1, roomId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("La chambre à supprimer n'existe plus.");
            }
        }
    }

    @Override
    public List<Reservation> findReservations() throws SQLException {
        return queryReservations("""
                SELECT r.id, e.prenom, e.nom, u.email, b.nom AS batiment, c.numero,
                       r.date_debut, r.date_fin, r.occupants, r.statut, r.motif_refus
                FROM reservation r
                JOIN etudiant e ON e.id = r.etudiant_id
                JOIN utilisateur u ON u.id = e.utilisateur_id
                JOIN chambre c ON c.id = r.chambre_id
                JOIN batiment b ON b.id = c.batiment_id
                ORDER BY CASE r.statut WHEN 'EN_ATTENTE' THEN 0 ELSE 1 END,
                         r.date_debut DESC, r.id DESC
                """, null);
    }

    @Override
    public List<Reservation> findStudentReservations(long userId) throws SQLException {
        String sql = """
                SELECT r.id, e.prenom, e.nom, u.email, b.nom AS batiment, c.numero,
                       r.date_debut, r.date_fin, r.occupants, r.statut, r.motif_refus
                FROM reservation r
                JOIN etudiant e ON e.id = r.etudiant_id
                JOIN utilisateur u ON u.id = e.utilisateur_id
                JOIN chambre c ON c.id = r.chambre_id
                JOIN batiment b ON b.id = c.batiment_id
                WHERE e.utilisateur_id = ?
                ORDER BY r.date_debut DESC, r.id DESC
                """;
        return queryReservations(sql, userId);
    }

    private List<Reservation> queryReservations(String sql, Long userId) throws SQLException {
        List<Reservation> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (userId != null) {
                statement.setLong(1, userId);
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    values.add(new Reservation(result.getLong("id"),
                            result.getString("prenom") + " " + result.getString("nom"),
                            result.getString("email"), result.getString("batiment"),
                            result.getString("numero"), result.getDate("date_debut").toLocalDate(),
                            result.getDate("date_fin").toLocalDate(), result.getInt("occupants"),
                            result.getString("statut"), result.getString("motif_refus")));
                }
            }
        }
        return values;
    }

    @Override
    public void updateReservationStatus(long reservationId, String status, String reason)
            throws SQLException {
        String sql = """
                UPDATE reservation SET statut = ?, motif_refus = ?
                WHERE id = ? AND statut IN ('EN_ATTENTE', 'CONFIRMEE')
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setString(2, reason);
            statement.setLong(3, reservationId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("La réservation n'existe plus ou n'est plus modifiable.");
            }
        }
    }

    @Override
    public void cancelStudentReservation(long userId, long reservationId) throws SQLException {
        String sql = """
                UPDATE reservation r JOIN etudiant e ON e.id = r.etudiant_id
                SET r.statut = 'ANNULEE'
                WHERE r.id = ? AND e.utilisateur_id = ?
                  AND r.statut IN ('EN_ATTENTE', 'CONFIRMEE')
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reservationId);
            statement.setLong(2, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Cette réservation ne peut pas être annulée.");
            }
        }
    }

    @Override
    public void createReservation(long userId, long roomId, LocalDate startDate, LocalDate endDate)
            throws SQLException {
        String sql = """
                INSERT INTO reservation
                    (etudiant_id, chambre_id, date_debut, date_fin, occupants, statut)
                SELECT e.id, ?, ?, ?, 1, 'EN_ATTENTE'
                FROM etudiant e WHERE e.utilisateur_id = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, roomId);
            statement.setDate(2, Date.valueOf(startDate));
            statement.setDate(3, Date.valueOf(endDate));
            statement.setLong(4, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le profil étudiant associé à cette session est introuvable.");
            }
        }
    }

    @Override
    public List<Incident> findIncidents() throws SQLException {
        return queryIncidents("""
                SELECT i.id, e.prenom, e.nom, b.nom AS batiment, c.numero, i.categorie,
                       i.description, i.priorite, i.statut, i.cree_le,
                       CONCAT(t.prenom, ' ', t.nom) AS technicien
                FROM incident i JOIN etudiant e ON e.id = i.etudiant_id
                JOIN chambre c ON c.id = i.chambre_id
                JOIN batiment b ON b.id = c.batiment_id
                LEFT JOIN technicien t ON t.id = i.technicien_id
                ORDER BY CASE i.priorite WHEN 'CRITIQUE' THEN 0 WHEN 'HAUTE' THEN 1 ELSE 2 END,
                         i.cree_le DESC
                """, null);
    }

    @Override
    public List<Incident> findStudentIncidents(long userId) throws SQLException {
        return queryIncidents("""
                SELECT i.id, e.prenom, e.nom, b.nom AS batiment, c.numero, i.categorie,
                       i.description, i.priorite, i.statut, i.cree_le,
                       CONCAT(t.prenom, ' ', t.nom) AS technicien
                FROM incident i JOIN etudiant e ON e.id = i.etudiant_id
                JOIN chambre c ON c.id = i.chambre_id
                JOIN batiment b ON b.id = c.batiment_id
                LEFT JOIN technicien t ON t.id = i.technicien_id
                WHERE e.utilisateur_id = ?
                ORDER BY i.cree_le DESC
                """, userId);
    }

    private List<Incident> queryIncidents(String sql, Long userId) throws SQLException {
        List<Incident> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (userId != null) {
                statement.setLong(1, userId);
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Timestamp createdAt = result.getTimestamp("cree_le");
                    values.add(new Incident(result.getLong("id"),
                            result.getString("prenom") + " " + result.getString("nom"),
                            result.getString("batiment"), result.getString("numero"),
                            result.getString("categorie"), result.getString("description"),
                            result.getString("priorite"), result.getString("statut"),
                            createdAt.toLocalDateTime(), result.getString("technicien")));
                }
            }
        }
        return values;
    }

    @Override
    public void updateIncidentStatus(long incidentId, String status) throws SQLException {
        String sql = "UPDATE incident SET statut = ? WHERE id = ?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setLong(2, incidentId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("L'incident à modifier n'existe plus.");
            }
        }
    }

    @Override
    public List<Technician> findTechnicians() throws SQLException {
        return queryTechnicians(true);
    }

    @Override
    public List<Technician> findAllTechnicians() throws SQLException {
        return queryTechnicians(false);
    }

    private List<Technician> queryTechnicians(boolean activeOnly) throws SQLException {
        List<Technician> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(activeOnly
                     ? "SELECT id, prenom, nom, specialite, actif FROM technicien WHERE actif = 1 ORDER BY nom, prenom"
                     : "SELECT id, prenom, nom, specialite, actif FROM technicien ORDER BY nom, prenom");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                values.add(new Technician(result.getLong("id"),
                        result.getString("prenom") + " " + result.getString("nom"),
                        result.getString("specialite"), result.getInt("actif") == 1));
            }
        }
        return values;
    }

    @Override
    public void saveTechnician(String firstName, String lastName, String specialty) throws SQLException {
        String sql = "INSERT INTO technicien (prenom, nom, specialite) VALUES (?, ?, ?)";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, firstName);
            statement.setString(2, lastName);
            statement.setString(3, specialty);
            statement.executeUpdate();
        }
    }

    @Override
    public void setTechnicianActive(long technicianId, boolean active) throws SQLException {
        String sql = "UPDATE technicien SET actif = ? WHERE id = ?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, active);
            statement.setLong(2, technicianId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le technicien à modifier n'existe plus.");
            }
        }
    }

    @Override
    public void assignIncident(long incidentId, long technicianId) throws SQLException {
        String sql = "UPDATE incident SET technicien_id = ? WHERE id = ?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, technicianId);
            statement.setLong(2, incidentId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("L'incident à assigner n'existe plus.");
            }
        }
    }

    @Override
    public void addIncidentComment(long incidentId, long userId, String comment) throws SQLException {
        String sql = """
                INSERT INTO commentaire_incident (incident_id, utilisateur_id, commentaire)
                SELECT i.id, ?, ? FROM incident i WHERE i.id = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, comment);
            statement.setLong(3, incidentId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("L'incident n'existe plus.");
            }
        }
    }

    @Override
    public void createIncident(long userId, String category, String description) throws SQLException {
        String sql = """
                INSERT INTO incident (etudiant_id, chambre_id, categorie, description, priorite, statut)
                SELECT e.id, r.chambre_id, ?, ?, 'NORMALE', 'NOUVEAU'
                FROM etudiant e JOIN reservation r ON r.etudiant_id = e.id
                WHERE e.utilisateur_id = ? AND r.statut = 'CONFIRMEE'
                  AND CURDATE() >= r.date_debut AND CURDATE() < r.date_fin
                ORDER BY r.date_debut DESC LIMIT 1
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, category);
            statement.setString(2, description);
            statement.setLong(3, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Aucune chambre occupée n'est associée à votre compte.");
            }
        }
    }

    @Override
    public List<StudentSummary> findStudents() throws SQLException {
        String sql = """
                SELECT e.id, u.id AS user_id, e.prenom, e.nom, u.email, u.actif, u.statut_approbation,
                       (SELECT c.numero FROM reservation r
                        JOIN chambre c ON c.id = r.chambre_id
                        WHERE r.etudiant_id = e.id AND r.statut = 'CONFIRMEE'
                          AND CURDATE() >= r.date_debut AND CURDATE() < r.date_fin
                        ORDER BY r.date_debut DESC LIMIT 1) AS numero_chambre
                FROM etudiant e JOIN utilisateur u ON u.id = e.utilisateur_id
                ORDER BY e.nom, e.prenom
                """;
        List<StudentSummary> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                values.add(new StudentSummary(result.getLong("id"), result.getLong("user_id"),
                        result.getString("prenom"),
                        result.getString("nom"), result.getString("email"),
                        result.getInt("actif") == 1, result.getString("statut_approbation"),
                        result.getString("numero_chambre")));
            }
        }
        return values;
    }

    @Override
    public void setStudentApproval(long userId, String status) throws SQLException {
        String sql = """
                UPDATE utilisateur SET statut_approbation = ?, actif = ?
                WHERE id = ? AND role = 'ETUDIANT' AND statut_approbation = 'EN_ATTENTE'
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setBoolean(2, "APPROUVE".equals(status));
            statement.setLong(3, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Cette inscription n'est plus en attente.");
            }
        }
    }

    @Override
    public void setStudentActive(long userId, boolean active) throws SQLException {
        String sql = "UPDATE utilisateur SET actif = ? WHERE id = ? AND role = 'ETUDIANT'";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, active);
            statement.setLong(2, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le compte étudiant à modifier est introuvable.");
            }
        }
    }

    @Override
    public List<PaymentSummary> findPayments(long userId) throws SQLException {
        String sql = """
                SELECT p.id, e.prenom, e.nom, periode, montant_attendu, montant_paye,
                       date_echeance,
                       CASE WHEN montant_paye >= montant_attendu THEN 'PAYE'
                            WHEN montant_paye > 0 THEN 'PARTIEL'
                            WHEN date_echeance < CURDATE() THEN 'EN_RETARD'
                            ELSE 'EN_ATTENTE' END AS statut
                FROM paiement p JOIN etudiant e ON e.id = p.etudiant_id
                WHERE e.utilisateur_id = ?
                ORDER BY periode DESC
                """;
        List<PaymentSummary> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    values.add(mapPayment(result));
                }
            }
        }
        return values;
    }

    @Override
    public List<PaymentSummary> findAllPayments() throws SQLException {
        String sql = """
                SELECT p.id, e.prenom, e.nom, p.periode, p.montant_attendu, p.montant_paye,
                       p.date_echeance,
                       CASE WHEN p.montant_paye >= p.montant_attendu THEN 'PAYE'
                            WHEN p.montant_paye > 0 THEN 'PARTIEL'
                            WHEN p.date_echeance < CURDATE() THEN 'EN_RETARD'
                            ELSE 'EN_ATTENTE' END AS statut
                FROM paiement p JOIN etudiant e ON e.id = p.etudiant_id
                ORDER BY p.date_echeance, e.nom, e.prenom
                """;
        List<PaymentSummary> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                values.add(mapPayment(result));
            }
        }
        return values;
    }

    @Override
    public void recordPayment(long paymentId, java.math.BigDecimal totalPaid) throws SQLException {
        String sql = """
                UPDATE paiement
                SET montant_paye = ?, date_paiement = CURDATE(),
                    statut = CASE
                            WHEN ? >= montant_attendu THEN 'PAYE'
                            WHEN ? > 0 THEN 'PARTIEL'
                            WHEN date_echeance < CURDATE() THEN 'EN_RETARD'
                            ELSE 'EN_ATTENTE'
                    END
                WHERE id = ? AND ? >= montant_paye AND ? <= montant_attendu
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, totalPaid);
            statement.setBigDecimal(2, totalPaid);
            statement.setBigDecimal(3, totalPaid);
            statement.setLong(4, paymentId);
            statement.setBigDecimal(5, totalPaid);
            statement.setBigDecimal(6, totalPaid);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le montant est invalide ou le paiement est déjà soldé.");
            }
        }
    }

    @Override
    public List<Announcement> findAnnouncements(boolean publishedOnly) throws SQLException {
        String sql = "SELECT id, titre, contenu, publiee, publiee_le FROM annonce "
                + (publishedOnly ? "WHERE publiee = 1 " : "")
                + "ORDER BY cree_le DESC";
        List<Announcement> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                Timestamp publishedAt = result.getTimestamp("publiee_le");
                values.add(new Announcement(result.getLong("id"), result.getString("titre"),
                        result.getString("contenu"), result.getInt("publiee") == 1,
                        publishedAt == null ? null : publishedAt.toLocalDateTime()));
            }
        }
        return values;
    }

    @Override
    public void saveAnnouncement(long userId, String title, String content, boolean publish)
            throws SQLException {
        String sql = """
                INSERT INTO annonce (gestionnaire_id, titre, contenu, publiee, publiee_le)
                SELECT g.id, ?, ?, ?, CASE WHEN ? = 1 THEN CURRENT_TIMESTAMP ELSE NULL END
                FROM gestionnaire g WHERE g.utilisateur_id = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, title);
            statement.setString(2, content);
            statement.setBoolean(3, publish);
            statement.setBoolean(4, publish);
            statement.setLong(5, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le compte gestionnaire associé à la session est introuvable.");
            }
        }
    }

    @Override
    public List<Visitor> findVisitors() throws SQLException {
        return queryVisitors("""
                SELECT v.id, e.prenom, e.nom, v.nom_visiteur, v.motif, v.entree_le, v.sortie_le
                FROM visiteur v JOIN etudiant e ON e.id = v.etudiant_id
                ORDER BY v.entree_le DESC
                """, null);
    }

    @Override
    public List<Visitor> findStudentVisitors(long userId) throws SQLException {
        return queryVisitors("""
                SELECT v.id, e.prenom, e.nom, v.nom_visiteur, v.motif, v.entree_le, v.sortie_le
                FROM visiteur v JOIN etudiant e ON e.id = v.etudiant_id
                WHERE e.utilisateur_id = ? ORDER BY v.entree_le DESC
                """, userId);
    }

    private List<Visitor> queryVisitors(String sql, Long userId) throws SQLException {
        List<Visitor> values = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (userId != null) {
                statement.setLong(1, userId);
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Timestamp checkedOut = result.getTimestamp("sortie_le");
                    values.add(new Visitor(result.getLong("id"),
                            result.getString("prenom") + " " + result.getString("nom"),
                            result.getString("nom_visiteur"), result.getString("motif"),
                            result.getTimestamp("entree_le").toLocalDateTime(),
                            checkedOut == null ? null : checkedOut.toLocalDateTime()));
                }
            }
        }
        return values;
    }

    @Override
    public void createVisitor(long userId, String name, String reason) throws SQLException {
        String sql = """
                INSERT INTO visiteur (etudiant_id, nom_visiteur, motif)
                SELECT id, ?, ? FROM etudiant WHERE utilisateur_id = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, reason);
            statement.setLong(3, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le profil étudiant associé à cette session est introuvable.");
            }
        }
    }

    @Override
    public void checkOutVisitor(long userId, long visitorId) throws SQLException {
        String sql = """
                UPDATE visiteur v JOIN etudiant e ON e.id = v.etudiant_id
                SET v.sortie_le = CURRENT_TIMESTAMP
                WHERE v.id = ? AND e.utilisateur_id = ? AND v.sortie_le IS NULL
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, visitorId);
            statement.setLong(2, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Ce visiteur est déjà sorti ou ne correspond pas à votre compte.");
            }
        }
    }

    @Override
    public void checkOutVisitorByManager(long visitorId) throws SQLException {
        String sql = "UPDATE visiteur SET sortie_le = CURRENT_TIMESTAMP WHERE id = ? AND sortie_le IS NULL";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, visitorId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Ce visiteur est déjà sorti ou n'existe plus.");
            }
        }
    }

    private PaymentSummary mapPayment(ResultSet result) throws SQLException {
        return new PaymentSummary(result.getLong("id"),
                result.getString("prenom") + " " + result.getString("nom"),
                result.getString("periode"),
                            result.getBigDecimal("montant_attendu"),
                            result.getBigDecimal("montant_paye"),
                            result.getDate("date_echeance").toLocalDate(),
                result.getString("statut"));
    }

    private Room mapRoom(ResultSet result) throws SQLException {
        return new Room(result.getLong("id"), result.getLong("batiment_id"),
                result.getString("batiment"), result.getString("numero"),
                result.getInt("etage"), result.getString("type_chambre"),
                result.getInt("capacite"), result.getBigDecimal("prix_mensuel"),
                result.getString("statut"), result.getString("description"));
    }

    private void bindRoom(PreparedStatement statement, Room room) throws SQLException {
        statement.setLong(1, room.buildingId());
        statement.setString(2, room.number());
        statement.setInt(3, room.floor());
        statement.setString(4, room.type());
        statement.setInt(5, room.capacity());
        statement.setBigDecimal(6, room.monthlyPrice());
        statement.setString(7, room.status());
        statement.setString(8, room.description());
    }
}
