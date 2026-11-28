package fr.homestudent.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class CsvExporter {
    private CsvExporter() {
    }

    public static void write(Path destination, List<String> headers, List<List<?>> rows)
            throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(headers.stream().map(CsvExporter::escape).reduce((left, right) -> left + "," + right)
                .orElse(""));
        for (List<?> row : rows) {
            lines.add(row.stream().map(CsvExporter::escape).reduce((left, right) -> left + "," + right)
                    .orElse(""));
        }
        Files.write(destination, lines, StandardCharsets.UTF_8);
    }

    private static String escape(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (text.startsWith("=") || text.startsWith("+") || text.startsWith("-")
                || text.startsWith("@") || text.startsWith("\t") || text.startsWith("\r")) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
