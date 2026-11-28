package fr.homestudent.util;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class Database {
    private final String jdbcUrl;
    private final String username;
    private final String password;

    public Database(String jdbcUrl, String username, String password) {
        if (jdbcUrl == null || (!jdbcUrl.startsWith("jdbc:mysql:")
                && !jdbcUrl.startsWith("jdbc:mariadb:"))) {
            throw new IllegalArgumentException("Cette version utilise une URL JDBC MySQL ou MariaDB.");
        }
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, username, password);
    }

    public void initialize() throws SQLException, IOException {
        try (Connection connection = getConnection();
             InputStream input = Database.class.getResourceAsStream("/db/schema.sql")) {
            if (input == null) {
                throw new IOException("Le script db/schema.sql est introuvable.");
            }
            String script = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            SqlScriptRunner.run(connection, script);
        }
    }
}
