package fr.homestudent;

import fr.homestudent.config.AppConfig;
import fr.homestudent.config.AppContext;
import fr.homestudent.dao.MySqlUserDao;
import fr.homestudent.dao.MySqlResidenceDao;
import fr.homestudent.service.AuthService;
import fr.homestudent.service.RegistrationService;
import fr.homestudent.service.ResidenceService;
import fr.homestudent.util.Database;
import fr.homestudent.util.Navigator;
import fr.homestudent.util.UserSession;
import javafx.application.Application;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.sql.SQLException;

public class HomeStudentApplication extends Application {
    private static final Logger LOGGER = LoggerFactory.getLogger(HomeStudentApplication.class);
    private AppConfig config;
    private AppContext context;

    @Override
    public void init() throws Exception {
        config = AppConfig.load();
        Database database = new Database(config.databaseUrl(), config.databaseUsername(),
                config.databasePassword());
        try {
            database.initialize();
        } catch (SQLException exception) {
            LOGGER.error("Impossible d'initialiser la base de données", exception);
            throw new IllegalStateException("Impossible d'initialiser la base de données.", exception);
        }

        MySqlUserDao userDao = new MySqlUserDao(database);
        ResidenceService residenceService = new ResidenceService(new MySqlResidenceDao(database));
        AuthService authService = new AuthService(userDao, config.maxFailedAttempts(),
                config.lockDurationMinutes());
        RegistrationService registrationService = new RegistrationService(userDao);
        context = new AppContext(authService, registrationService,
                residenceService, new UserSession());
    }

    @Override
    public void start(Stage stage) throws IOException {
        Navigator navigator = new Navigator(stage, context, config.applicationName());
        navigator.showLogin();
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
