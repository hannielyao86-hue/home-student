package fr.homestudent.dao;

import fr.homestudent.model.User;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

public interface UserDao {
    Optional<User> findByEmail(String email) throws SQLException;

    void recordFailedAttempt(long userId, int maxAttempts, Instant lockUntil) throws SQLException;

    void clearFailedAttempts(long userId) throws SQLException;

    void markLoginSuccessful(long userId) throws SQLException;

    void registerPendingStudent(String email, String passwordHash, String firstName,
                                String lastName) throws SQLException;

    void changePassword(long userId, String passwordHash) throws SQLException;
}
