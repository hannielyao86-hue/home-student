package fr.homestudent.util;

import fr.homestudent.config.AppContext;
import fr.homestudent.controller.LoginController;
import fr.homestudent.controller.ManagerDashboardController;
import fr.homestudent.controller.RegisterController;
import fr.homestudent.controller.StudentDashboardController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class Navigator {
    private final Stage stage;
    private final AppContext context;
    private final String applicationName;

    public Navigator(Stage stage, AppContext context, String applicationName) {
        this.stage = stage;
        this.context = context;
        this.applicationName = applicationName;
        stage.setMinWidth(900);
        stage.setMinHeight(620);
    }

    public void showLogin() throws IOException {
        show("login-view.fxml");
    }

    public void showRegistration() throws IOException {
        show("register-view.fxml");
    }

    public void showManagerDashboard() throws IOException {
        show("manager-dashboard.fxml");
    }

    public void showStudentDashboard() throws IOException {
        show("student-dashboard.fxml");
    }

    private void show(String viewName) throws IOException {
        URL view = getClass().getResource("/fxml/" + viewName);
        if (view == null) {
            throw new IOException("Vue FXML introuvable : /fxml/" + viewName);
        }
        FXMLLoader loader = new FXMLLoader(view);
        loader.setControllerFactory(controllerType -> {
            if (controllerType == LoginController.class) {
                return new LoginController(context.authService(), context.userSession(), this);
            }
            if (controllerType == RegisterController.class) {
                return new RegisterController(context.registrationService(), this);
            }
            if (controllerType == ManagerDashboardController.class) {
                return new ManagerDashboardController(context.authService(), context.residenceService(),
                        context.userSession(), this);
            }
            if (controllerType == StudentDashboardController.class) {
                return new StudentDashboardController(context.authService(), context.residenceService(),
                        context.userSession(), this);
            }
            throw new IllegalStateException("Contrôleur FXML non configuré : " + controllerType.getName());
        });

        Parent root = loader.load();
        Scene scene = new Scene(root);
        URL stylesheet = getClass().getResource("/css/app.css");
        if (stylesheet == null) {
            throw new IOException("Feuille de style introuvable : /css/app.css");
        }
        scene.getStylesheets().add(stylesheet.toExternalForm());
        stage.setTitle(applicationName);
        stage.setScene(scene);
    }
}
