package fr.homestudent.dao;

import fr.homestudent.config.AppConfig;
import fr.homestudent.service.ResidenceService;
import fr.homestudent.util.Database;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;

@EnabledIfSystemProperty(named = "home.student.db.integration", matches = "true")
class MySqlResidenceDaoIntegrationTest {
    @Test
    void initializesSchemaAndReadsManagerAndStudentModules() throws Exception {
        AppConfig config = AppConfig.load();
        Database database = new Database(config.databaseUrl(), config.databaseUsername(),
                config.databasePassword());
        database.initialize();
        ResidenceService service = new ResidenceService(new MySqlResidenceDao(database));

        assertNotNull(service.getManagerStats());
        assertFalse(service.getAllBuildings().isEmpty());
        assertFalse(service.getRooms().isEmpty());
        assertFalse(service.getAvailableRooms(LocalDate.now().plusDays(1),
                LocalDate.now().plusMonths(1)).isEmpty());
        assertFalse(service.getReservations().isEmpty());
        assertFalse(service.getStudentReservations(2).isEmpty());
        assertFalse(service.getIncidents().isEmpty());
        assertFalse(service.getStudentIncidents(2).isEmpty());
        assertFalse(service.getStudents().isEmpty());
        assertFalse(service.getAllPayments().isEmpty());
        assertFalse(service.getStudentPayments(2).isEmpty());
        assertFalse(service.getAnnouncements(false).isEmpty());
        assertFalse(service.getAnnouncements(true).isEmpty());
        assertNotNull(service.getVisitors());
        assertFalse(service.getAllTechnicians().isEmpty());
    }
}
