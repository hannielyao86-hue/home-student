package fr.homestudent.service;

import fr.homestudent.dao.ResidenceDao;
import fr.homestudent.model.Reservation;
import fr.homestudent.model.Room;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResidenceServiceTest {
    @Test
    void rejectsRoomWithoutPositivePriceBeforeDatabaseAccess() {
        ResidenceService service = serviceThatMustNotReachDao();
        Room room = new Room(0, 1, "Résidence", "101", 1, "SIMPLE", 1,
                BigDecimal.ZERO, "LIBRE", "");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.saveRoom(room));

        assertEquals(true, error.getMessage().contains("prix positif"));
    }

    @Test
    void rejectsReservationWithInvalidDateRangeBeforeDatabaseAccess() {
        ResidenceService service = serviceThatMustNotReachDao();

        assertThrows(IllegalArgumentException.class,
                () -> service.requestReservation(1, 1,
                        LocalDate.now().plusDays(2), LocalDate.now().plusDays(1)));
    }

    @Test
    void requiresAReasonToRejectReservation() {
        ResidenceService service = serviceThatMustNotReachDao();
        Reservation reservation = reservation("EN_ATTENTE");

        assertThrows(IllegalArgumentException.class,
                () -> service.rejectReservation(reservation, " "));
    }

    @Test
    void onlyAllowsPendingReservationsToBeAccepted() {
        ResidenceService service = serviceThatMustNotReachDao();

        assertThrows(IllegalArgumentException.class,
                () -> service.acceptReservation(reservation("CONFIRMEE")));
    }

    private ResidenceService serviceThatMustNotReachDao() {
        ResidenceDao dao = (ResidenceDao) Proxy.newProxyInstance(
                ResidenceDao.class.getClassLoader(),
                new Class<?>[]{ResidenceDao.class},
                (proxy, method, args) -> {
                    throw new AssertionError("Invalid input reached DAO method " + method.getName());
                });
        return new ResidenceService(dao);
    }

    private Reservation reservation(String status) {
        return new Reservation(1, "Alex Étudiant", "etudiant@example.fr",
                "Résidence", "101", LocalDate.now(), LocalDate.now().plusMonths(1),
                1, status, null);
    }
}
