package fr.homestudent.controller;

import fr.homestudent.service.RegistrationException;
import fr.homestudent.service.RegistrationService;
import fr.homestudent.service.ServiceException;
import fr.homestudent.util.Navigator;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class RegisterController {
    private static final Logger LOGGER = LoggerFactory.getLogger(RegisterController.class);
    private final RegistrationService registrationService;
    private final Navigator navigator;

    @FXML
    private TextField firstNameField;
    @FXML
    private TextField lastNameField;
    @FXML
    private TextField emailField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private PasswordField confirmPasswordField;
    @FXML
    private Label errorLabel;

    public RegisterController(RegistrationService registrationService, Navigator navigator) {
        this.registrationService = registrationService;
        this.navigator = navigator;
    }

    @FXML
    private void handleRegistration() {
        errorLabel.setText("");
        if (!passwordField.getText().equals(confirmPasswordField.getText())) {
            errorLabel.setText("Les mots de passe ne correspondent pas.");
            return;
        }
        try {
            registrationService.registerStudent(emailField.getText(), firstNameField.getText(),
                    lastNameField.getText(), passwordField.getText());
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Demande envoyée");
            alert.setHeaderText("Inscription enregistrée");
            alert.setContentText("Votre compte sera accessible après validation par le gestionnaire.");
            alert.showAndWait();
            navigator.showLogin();
        } catch (RegistrationException exception) {
            errorLabel.setText(exception.getMessage());
        } catch (ServiceException exception) {
            LOGGER.error("Erreur du service d'inscription", exception);
            errorLabel.setText("L'inscription est momentanément indisponible. Réessayez plus tard.");
        } catch (IOException exception) {
            LOGGER.error("Impossible de revenir à l'écran de connexion", exception);
            errorLabel.setText("L'écran de connexion ne peut pas être affiché.");
        }
    }

    @FXML
    private void backToLogin() {
        try {
            navigator.showLogin();
        } catch (IOException exception) {
            LOGGER.error("Impossible d'ouvrir l'écran de connexion", exception);
            errorLabel.setText("L'écran de connexion ne peut pas être affiché.");
        }
    }
}
