package fr.homestudent.service;

import fr.homestudent.dao.UserDao;
import fr.homestudent.model.ApprovalStatus;
import fr.homestudent.model.User;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;

public class AuthService {
    private static final String INVALID_CREDENTIALS = "Adresse e-mail ou mot de passe incorrect.";

    private final UserDao userDao;
    private final int maxFailedAttempts;
    private final long lockDurationMinutes;

    public AuthService(UserDao userDao, int maxFailedAttempts, long lockDurationMinutes) {
        if (maxFailedAttempts < 1 || lockDurationMinutes < 1) {
            throw new IllegalArgumentException("Les paramètres de verrouillage doivent être positifs.");
        }
        this.userDao = userDao;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockDurationMinutes = lockDurationMinutes;
    }

    public User authenticate(String email, String password) throws AuthenticationException {
        if (email == null || email.isBlank() || password == null || password.isEmpty()) {
            throw new AuthenticationException(INVALID_CREDENTIALS);
        }

        Optional<User> result;
        try {
            result = userDao.findByEmail(email.trim().toLowerCase(Locale.ROOT));
        } catch (SQLException exception) {
            throw new ServiceException("La base de données n'a pas pu vérifier le compte.", exception);
        }
        if (result.isEmpty()) {
            throw new AuthenticationException(INVALID_CREDENTIALS);
        }

        User user = result.get();
        Instant now = Instant.now();
        if (user.lockedUntil() != null && user.lockedUntil().isAfter(now)) {
            long minutesLeft = Math.max(1, Duration.between(now, user.lockedUntil()).toMinutes() + 1);
            throw new AuthenticationException(
                    "Compte temporairement verrouillé. Réessayez dans " + minutesLeft + " minute(s).");
        }

        int failedAttempts = user.failedAttempts();
        try {
            if (user.lockedUntil() != null) {
                userDao.clearFailedAttempts(user.id());
                failedAttempts = 0;
            }
            if (!BCrypt.checkpw(password, user.passwordHash())) {
                boolean willLock = failedAttempts + 1 >= maxFailedAttempts;
                Instant lockUntil = willLock
                        ? Instant.now().plus(lockDurationMinutes, ChronoUnit.MINUTES)
                        : null;
                userDao.recordFailedAttempt(user.id(), maxFailedAttempts, lockUntil);
                if (willLock) {
                    throw new AuthenticationException(
                            "Trop de tentatives. Le compte est verrouillé pendant "
                                    + lockDurationMinutes + " minute(s).");
                }
                throw new AuthenticationException(INVALID_CREDENTIALS);
            }
            if (!user.active()) {
                throw new AuthenticationException("Ce compte est désactivé. Contactez le gestionnaire.");
            }
            if (user.approvalStatus() == ApprovalStatus.EN_ATTENTE) {
                throw new AuthenticationException("Votre inscription est en attente de validation.");
            }
            if (user.approvalStatus() == ApprovalStatus.REFUSE) {
                throw new AuthenticationException("Votre inscription a été refusée. Contactez le gestionnaire.");
            }
            userDao.markLoginSuccessful(user.id());
            return user;
        } catch (SQLException exception) {
            throw new ServiceException("La connexion n'a pas pu être enregistrée.", exception);
        }
    }

    public User changePassword(User user, String currentPassword, String newPassword)
            throws AuthenticationException {
        if (user == null || currentPassword == null || newPassword == null) {
            throw new AuthenticationException("Tous les champs sont obligatoires.");
        }
        if (!BCrypt.checkpw(currentPassword, user.passwordHash())) {
            throw new AuthenticationException("Le mot de passe actuel est incorrect.");
        }
        if (newPassword.length() < 10) {
            throw new AuthenticationException("Le nouveau mot de passe doit contenir au moins 10 caractères.");
        }
        String passwordHash = BCrypt.hashpw(newPassword, BCrypt.gensalt(12));
        try {
            userDao.changePassword(user.id(), passwordHash);
            return new User(user.id(), user.email(), passwordHash, user.role(), user.active(),
                    user.approvalStatus(), 0, null);
        } catch (SQLException exception) {
            throw new ServiceException("Le mot de passe n'a pas pu être modifié.", exception);
        }
    }
}
