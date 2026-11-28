package fr.homestudent.controller;

import fr.homestudent.model.User;
import fr.homestudent.service.AuthService;
import fr.homestudent.service.AuthenticationException;
import fr.homestudent.service.ServiceException;
import fr.homestudent.util.UserSession;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.GridPane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PasswordChangeDialog {
    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordChangeDialog.class);

    private PasswordChangeDialog() {
    }

    public static void show(AuthService authService, UserSession userSession) {
        User user = userSession.currentUser()
                .orElseThrow(() -> new IllegalStateException("Aucune session utilisateur active."));
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Sécurité du compte");
        dialog.setHeaderText("Modifier votre mot de passe");
        ButtonType saveButton = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButton, ButtonType.CANCEL);

        PasswordField currentPassword = new PasswordField();
        PasswordField newPassword = new PasswordField();
        PasswordField confirmation = new PasswordField();
        currentPassword.setPromptText("Mot de passe actuel");
        newPassword.setPromptText("10 caractères minimum");
        confirmation.setPromptText("Confirmez le nouveau mot de passe");

        GridPane fields = new GridPane();
        fields.setHgap(12);
        fields.setVgap(10);
        fields.setPadding(new Insets(16));
        fields.addRow(0, new Label("Actuel"), currentPassword);
        fields.addRow(1, new Label("Nouveau"), newPassword);
        fields.addRow(2, new Label("Confirmation"), confirmation);
        dialog.getDialogPane().setContent(fields);

        dialog.showAndWait().filter(saveButton::equals).ifPresent(result -> {
            if (!newPassword.getText().equals(confirmation.getText())) {
                showMessage(Alert.AlertType.WARNING, "Les nouveaux mots de passe ne correspondent pas.");
                return;
            }
            try {
                User updatedUser = authService.changePassword(user, currentPassword.getText(),
                        newPassword.getText());
                userSession.updateUser(updatedUser);
                showMessage(Alert.AlertType.INFORMATION, "Votre mot de passe a été modifié.");
            } catch (AuthenticationException exception) {
                showMessage(Alert.AlertType.WARNING, exception.getMessage());
            } catch (ServiceException exception) {
                LOGGER.error("Erreur du service de modification du mot de passe", exception);
                showMessage(Alert.AlertType.ERROR, "Le mot de passe n'a pas pu être modifié.");
            }
        });
    }

    private static void showMessage(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
