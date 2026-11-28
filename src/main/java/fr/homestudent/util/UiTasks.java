package fr.homestudent.util;

import fr.homestudent.service.ServiceException;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class UiTasks {
    private static final Logger LOGGER = LoggerFactory.getLogger(UiTasks.class);

    private UiTasks() {
    }

    public static <T> void run(Supplier<T> operation, Consumer<T> onSuccess, String failureTitle) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() {
                return operation.get();
            }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> {
            Throwable error = task.getException();
            if (error instanceof IllegalArgumentException) {
                LOGGER.warn("{} : {}", failureTitle, error.getMessage());
            } else {
                LOGGER.error(failureTitle, error);
            }
            String message = error instanceof ServiceException || error instanceof IllegalArgumentException
                    ? error.getMessage() : "Une erreur inattendue est survenue. Consultez les journaux.";
            Alert alert = new Alert(Alert.AlertType.ERROR, message);
            alert.setHeaderText(failureTitle);
            alert.showAndWait();
        });
        Thread worker = new Thread(task, "home-student-database-task");
        worker.setDaemon(true);
        worker.start();
    }

    public static void runAction(Runnable operation, Runnable onSuccess, String failureTitle) {
        run(() -> {
            operation.run();
            return null;
        }, ignored -> onSuccess.run(), failureTitle);
    }
}
