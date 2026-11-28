package fr.homestudent.service;

import fr.homestudent.dao.UserDao;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;
import java.util.Locale;
import java.util.regex.Pattern;

public class RegistrationService {
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", Pattern.CASE_INSENSITIVE);
    private final UserDao userDao;

    public RegistrationService(UserDao userDao) {
        this.userDao = userDao;
    }

    public void registerStudent(String email, String firstName, String lastName, String password)
            throws RegistrationException {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String normalizedFirstName = firstName == null ? "" : firstName.trim();
        String normalizedLastName = lastName == null ? "" : lastName.trim();

        if (!EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            throw new RegistrationException("Saisissez une adresse e-mail valide.");
        }
        if (normalizedFirstName.isBlank() || normalizedLastName.isBlank()) {
            throw new RegistrationException("Le prénom et le nom sont obligatoires.");
        }
        if (password == null || password.length() < 10) {
            throw new RegistrationException("Le mot de passe doit contenir au moins 10 caractères.");
        }

        String passwordHash = BCrypt.hashpw(password, BCrypt.gensalt(12));
        try {
            userDao.registerPendingStudent(normalizedEmail, passwordHash,
                    normalizedFirstName, normalizedLastName);
        } catch (SQLException exception) {
            if (exception.getErrorCode() == 1062) {
                throw new RegistrationException("Cette adresse e-mail possède déjà un compte.");
            }
            throw new ServiceException("L'inscription n'a pas pu être enregistrée.", exception);
        }
    }
}
