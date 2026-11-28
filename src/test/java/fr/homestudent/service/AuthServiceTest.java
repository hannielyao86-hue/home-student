package fr.homestudent.service;

import fr.homestudent.dao.UserDao;
import fr.homestudent.model.ApprovalStatus;
import fr.homestudent.model.User;
import fr.homestudent.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {
    private InMemoryUserDao userDao;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userDao = new InMemoryUserDao();
        authService = new AuthService(userDao, 5, 15);
    }

    @Test
    void authenticatesApprovedStudent() throws Exception {
        User user = authService.authenticate("ETUDIANT@home-student.fr", "password");

        assertEquals("etudiant@home-student.fr", user.email());
    }

    @Test
    void locksAccountAfterConfiguredFailedAttempts() {
        for (int attempt = 1; attempt < 5; attempt++) {
            assertThrows(AuthenticationException.class,
                    () -> authService.authenticate("etudiant@home-student.fr", "wrong-password"));
        }

        AuthenticationException lockout = assertThrows(AuthenticationException.class,
                () -> authService.authenticate("etudiant@home-student.fr", "wrong-password"));
        assertTrue(lockout.getMessage().contains("verrouillé"));
        AuthenticationException retry = assertThrows(AuthenticationException.class,
                () -> authService.authenticate("etudiant@home-student.fr", "password"));
        assertTrue(retry.getMessage().contains("verrouillé"));
    }

    @Test
    void registrationCreatesAccountAwaitingApproval() throws Exception {
        RegistrationService registrationService = new RegistrationService(userDao);
        registrationService.registerStudent("new.student@example.fr", "Camille", "Martin",
                "long-password-2026");

        AuthenticationException pending = assertThrows(AuthenticationException.class,
                () -> authService.authenticate("new.student@example.fr", "long-password-2026"));
        assertEquals("Votre inscription est en attente de validation.", pending.getMessage());
    }

    @Test
    void changesPasswordAndAllowsNextLogin() throws Exception {
        User user = authService.authenticate("etudiant@home-student.fr", "password");
        User updated = authService.changePassword(user, "password", "new-password-2026");

        assertEquals(user.email(), authService.authenticate(user.email(), "new-password-2026").email());
        assertTrue(BCrypt.checkpw("new-password-2026", updated.passwordHash()));
    }

    private static final class InMemoryUserDao implements UserDao {
        private final Map<Long, User> usersById = new HashMap<>();
        private long nextId = 3;

        private InMemoryUserDao() {
            String passwordHash = BCrypt.hashpw("password", BCrypt.gensalt(10));
            usersById.put(1L, new User(1, "gestionnaire@home-student.fr", passwordHash,
                    UserRole.GESTIONNAIRE, true, ApprovalStatus.APPROUVE, 0, null));
            usersById.put(2L, new User(2, "etudiant@home-student.fr", passwordHash,
                    UserRole.ETUDIANT, true, ApprovalStatus.APPROUVE, 0, null));
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return usersById.values().stream()
                    .filter(user -> user.email().equalsIgnoreCase(email))
                    .findFirst();
        }

        @Override
        public void recordFailedAttempt(long userId, int maxAttempts, Instant lockUntil) {
            User user = getUser(userId);
            int failedAttempts = user.failedAttempts() + 1;
            Instant lockedUntil = failedAttempts >= maxAttempts ? lockUntil : user.lockedUntil();
            usersById.put(userId, copy(user, user.passwordHash(), failedAttempts, lockedUntil));
        }

        @Override
        public void clearFailedAttempts(long userId) {
            User user = getUser(userId);
            usersById.put(userId, copy(user, user.passwordHash(), 0, null));
        }

        @Override
        public void markLoginSuccessful(long userId) {
            clearFailedAttempts(userId);
        }

        @Override
        public void registerPendingStudent(String email, String passwordHash, String firstName,
                                           String lastName) throws SQLException {
            if (findByEmail(email).isPresent()) {
                throw new SQLException("Duplicate email", "23000", 1062);
            }
            long id = nextId++;
            usersById.put(id, new User(id, email.toLowerCase(Locale.ROOT), passwordHash,
                    UserRole.ETUDIANT, true, ApprovalStatus.EN_ATTENTE, 0, null));
        }

        @Override
        public void changePassword(long userId, String passwordHash) {
            User user = getUser(userId);
            usersById.put(userId, copy(user, passwordHash, 0, null));
        }

        private User getUser(long userId) {
            User user = usersById.get(userId);
            if (user == null) {
                throw new IllegalArgumentException("Unknown test user: " + userId);
            }
            return user;
        }

        private User copy(User user, String passwordHash, int failedAttempts, Instant lockedUntil) {
            return new User(user.id(), user.email(), passwordHash, user.role(), user.active(),
                    user.approvalStatus(), failedAttempts, lockedUntil);
        }
    }
}
