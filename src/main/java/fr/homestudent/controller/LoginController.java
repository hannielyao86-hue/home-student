package fr.homestudent.controller;

import fr.homestudent.model.User;
import fr.homestudent.model.UserRole;
import fr.homestudent.service.AuthService;
import fr.homestudent.service.AuthenticationException;
import fr.homestudent.service.ServiceException;
import fr.homestudent.util.Navigator;
import fr.homestudent.util.UserSession;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class LoginController {
    private static final Logger LOGGER = LoggerFactory.getLogger(LoginController.class);
    private final AuthService authService;
    private final UserSession userSession;
    private final Navigator navigator;

    @FXML
    private TextField emailField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Label errorLabel;

    public LoginController(AuthService authService, UserSession userSession, Navigator navigator) {
        this.authService = authService;
        this.userSession = userSession;
        this.navigator = navigator;
    }

    @FXML
    private void handleLogin() {
        errorLabel.setText("");
        try {
            User user = authService.authenticate(emailField.getText(), passwordField.getText());
            userSession.signIn(user);
            if (user.role() == UserRole.GESTIONNAIRE || user.role() == UserRole.ADMIN) {
                navigator.showManagerDashboard();
            } else {
                navigator.showStudentDashboard();
            }
        } catch (AuthenticationException exception) {
            errorLabel.setText(exception.getMessage());
        } catch (ServiceException exception) {
            LOGGER.error("Erreur du service d'authentification", exception);
            errorLabel.setText("La connexion est momentanément indisponible. Réessayez plus tard.");
        } catch (IOException exception) {
            LOGGER.error("Impossible d'ouvrir l'espace utilisateur", exception);
            errorLabel.setText("L'écran demandé ne peut pas être affiché.");
        }
    }

    @FXML
    private void openRegistration() {
        try {
            navigator.showRegistration();
        } catch (IOException exception) {
            LOGGER.error("Impossible d'ouvrir le formulaire d'inscription", exception);
            showError("Le formulaire d'inscription ne peut pas être affiché.");
        }
    }

    @FXML
    private void showPasswordHelp() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Réinitialisation du mot de passe");
        alert.setHeaderText("Contactez le gestionnaire de la résidence");
        alert.setContentText("La réinitialisation par courriel n'est pas configurée dans cette version.");
        alert.showAndWait();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setHeaderText("Navigation impossible");
        alert.showAndWait();
    }
}
