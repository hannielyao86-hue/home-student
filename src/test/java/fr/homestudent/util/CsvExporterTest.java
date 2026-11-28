package fr.homestudent.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvExporterTest {
    @Test
    void quotesFieldsAndNeutralizesSpreadsheetFormulas(@TempDir Path directory) throws Exception {
        Path output = directory.resolve("export.csv");

        CsvExporter.write(output, List.of("Nom", "Note"),
                List.of(List.of("Martin, Alex", "=1+1")));

        assertEquals("\"Nom\",\"Note\"" + System.lineSeparator()
                        + "\"Martin, Alex\",\"'=1+1\"" + System.lineSeparator(),
                Files.readString(output));
    }
}
