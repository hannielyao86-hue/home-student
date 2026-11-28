package fr.homestudent.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public record AppConfig(String applicationName, String databaseUrl, String databaseUsername,
                        String databasePassword,
                        int maxFailedAttempts, long lockDurationMinutes) {
    public static AppConfig load() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = AppConfig.class.getResourceAsStream("/application.properties")) {
            if (input == null) {
                throw new IOException("Le fichier application.properties est introuvable.");
            }
            properties.load(input);
        }

        return new AppConfig(
                properties.getProperty("app.name", "Home Student"),
                setting(properties, "database.url", "home.student.database.url",
                        "HOME_STUDENT_DB_URL"),
                setting(properties, "database.username", "home.student.database.username",
                        "HOME_STUDENT_DB_USERNAME"),
                setting(properties, "database.password", "home.student.database.password",
                        "HOME_STUDENT_DB_PASSWORD"),
                Integer.parseInt(properties.getProperty("auth.max-failed-attempts", "5")),
                Long.parseLong(properties.getProperty("auth.lock-duration-minutes", "15"))
        );
    }

    private static String setting(Properties properties, String property, String systemProperty,
                                  String environmentVariable) {
        String systemValue = System.getProperty(systemProperty);
        if (systemValue != null) {
            return systemValue;
        }
        String environmentValue = System.getenv(environmentVariable);
        if (environmentValue != null) {
            return environmentValue;
        }
        return properties.getProperty(property, "");
    }
}
