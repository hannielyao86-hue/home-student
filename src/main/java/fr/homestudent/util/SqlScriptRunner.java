package fr.homestudent.util;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;

final class SqlScriptRunner {
    private SqlScriptRunner() {
    }

    static void run(Connection connection, String script) throws SQLException {
        StringBuilder statementBuffer = new StringBuilder();
        String delimiter = ";";
        try (Statement statement = connection.createStatement()) {
            for (String line : script.split("\\R")) {
                String trimmed = line.trim();
                if (trimmed.toUpperCase(Locale.ROOT).startsWith("DELIMITER ")) {
                    if (!statementBuffer.isEmpty()) {
                        throw new SQLException("DELIMITER ne peut être modifié au milieu d'une instruction.");
                    }
                    delimiter = trimmed.substring("DELIMITER ".length()).trim();
                    continue;
                }
                if (statementBuffer.isEmpty() && (trimmed.isEmpty() || trimmed.startsWith("--"))) {
                    continue;
                }
                statementBuffer.append(line).append('\n');
                if (trimmed.endsWith(delimiter)) {
                    String sql = statementBuffer.toString().stripTrailing();
                    sql = sql.substring(0, sql.length() - delimiter.length()).stripTrailing();
                    statement.execute(sql);
                    statementBuffer.setLength(0);
                }
            }
        }
        if (!statementBuffer.toString().isBlank()) {
            throw new SQLException("Le script SQL se termine par une instruction incomplète.");
        }
    }
}
