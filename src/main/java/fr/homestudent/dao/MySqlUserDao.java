package fr.homestudent.dao;

import fr.homestudent.model.ApprovalStatus;
import fr.homestudent.model.User;
import fr.homestudent.model.UserRole;
import fr.homestudent.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

public class MySqlUserDao implements UserDao {
    private final Database database;

    public MySqlUserDao(Database database) {
        this.database = database;
    }

    @Override
    public Optional<User> findByEmail(String email) throws SQLException {
        String sql = """
                SELECT id, email, mot_de_passe_hash, role, actif, statut_approbation,
                       tentatives_echouees, verrouille_jusqua
                FROM utilisateur
                WHERE email = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapUser(result));
            }
        }
    }

    @Override
    public void recordFailedAttempt(long userId, int maxAttempts, Instant lockUntil) throws SQLException {
        String sql = """
                UPDATE utilisateur
                SET tentatives_echouees = tentatives_echouees + 1,
                    verrouille_jusqua = CASE
                        WHEN tentatives_echouees + 1 >= ? THEN ? ELSE verrouille_jusqua END,
                    modifie_le = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, maxAttempts);
            statement.setTimestamp(2, lockUntil == null ? null : Timestamp.from(lockUntil));
            statement.setLong(3, userId);
            statement.executeUpdate();
        }
    }

    @Override
    public void clearFailedAttempts(long userId) throws SQLException {
        executeUserUpdate("""
                UPDATE utilisateur SET tentatives_echouees = 0, verrouille_jusqua = NULL,
                    modifie_le = CURRENT_TIMESTAMP WHERE id = ?
                """, userId);
    }

    @Override
    public void markLoginSuccessful(long userId) throws SQLException {
        executeUserUpdate("""
                UPDATE utilisateur SET tentatives_echouees = 0, verrouille_jusqua = NULL,
                    derniere_connexion = CURRENT_TIMESTAMP, modifie_le = CURRENT_TIMESTAMP
                WHERE id = ?
                """, userId);
    }

    @Override
    public void registerPendingStudent(String email, String passwordHash, String firstName,
                                       String lastName) throws SQLException {
        String createUser = """
                INSERT INTO utilisateur (email, mot_de_passe_hash, role, actif, statut_approbation)
                VALUES (?, ?, 'ETUDIANT', 1, 'EN_ATTENTE')
                """;
        String createStudent = """
                INSERT INTO etudiant (utilisateur_id, prenom, nom) VALUES (?, ?, ?)
                """;
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long userId;
                try (PreparedStatement userStatement =
                             connection.prepareStatement(createUser, Statement.RETURN_GENERATED_KEYS)) {
                    userStatement.setString(1, email);
                    userStatement.setString(2, passwordHash);
                    userStatement.executeUpdate();
                    try (ResultSet keys = userStatement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("La création du compte n'a retourné aucun identifiant.");
                        }
                        userId = keys.getLong(1);
                    }
                }
                try (PreparedStatement studentStatement = connection.prepareStatement(createStudent)) {
                    studentStatement.setLong(1, userId);
                    studentStatement.setString(2, firstName);
                    studentStatement.setString(3, lastName);
                    studentStatement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    @Override
    public void changePassword(long userId, String passwordHash) throws SQLException {
        String sql = """
                UPDATE utilisateur SET mot_de_passe_hash = ?, tentatives_echouees = 0,
                    verrouille_jusqua = NULL, modifie_le = CURRENT_TIMESTAMP WHERE id = ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, passwordHash);
            statement.setLong(2, userId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le compte à mettre à jour n'existe plus.");
            }
        }
    }

    private void executeUserUpdate(String sql, long userId) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }

    private User mapUser(ResultSet result) throws SQLException {
        Timestamp lockedUntil = result.getTimestamp("verrouille_jusqua");
        return new User(
                result.getLong("id"),
                result.getString("email"),
                result.getString("mot_de_passe_hash"),
                UserRole.valueOf(result.getString("role")),
                result.getInt("actif") == 1,
                ApprovalStatus.valueOf(result.getString("statut_approbation")),
                result.getInt("tentatives_echouees"),
                lockedUntil == null ? null : lockedUntil.toInstant()
        );
    }
}
