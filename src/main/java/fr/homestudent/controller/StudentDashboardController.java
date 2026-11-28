package fr.homestudent.controller;

import fr.homestudent.model.Incident;
import fr.homestudent.model.Announcement;
import fr.homestudent.model.PaymentSummary;
import fr.homestudent.model.Reservation;
import fr.homestudent.model.Room;
import fr.homestudent.model.Visitor;
import fr.homestudent.service.AuthService;
import fr.homestudent.service.ResidenceService;
import fr.homestudent.util.Navigator;
import fr.homestudent.util.UiTasks;
import fr.homestudent.util.UserSession;
import javafx.fxml.FXML;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

public class StudentDashboardController {
    private static final Logger LOGGER = LoggerFactory.getLogger(StudentDashboardController.class);
    private final AuthService authService;
    private final ResidenceService residenceService;
    private final UserSession userSession;
    private final Navigator navigator;

    @FXML
    private Label userLabel;
    @FXML
    private Label pageTitle;
    @FXML
    private StackPane contentPane;

    public StudentDashboardController(AuthService authService, ResidenceService residenceService,
                                      UserSession userSession, Navigator navigator) {
        this.authService = authService;
        this.residenceService = residenceService;
        this.userSession = userSession;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        userLabel.setText(userSession.currentUser().map(user -> user.email()).orElse(""));
        showDashboard();
    }

    @FXML
    private void showDashboard() {
        pageTitle.setText("Mon tableau de bord");
        long userId = currentUserId();
        VBox page = new VBox(16);
        page.getStyleClass().add("page-content");
        page.getChildren().add(new Label("Votre situation"));
        contentPane.getChildren().setAll(page);
        UiTasks.run(() -> new StudentSnapshot(residenceService.getStudentReservations(userId),
                        residenceService.getStudentPayments(userId),
                        residenceService.getStudentIncidents(userId)),
                snapshot -> renderDashboard(page, snapshot), "Chargement de votre tableau de bord");
    }

    private void renderDashboard(VBox page, StudentSnapshot snapshot) {
        LocalDate today = LocalDate.now();
        Reservation activeReservation = snapshot.reservations().stream()
                .filter(item -> "CONFIRMEE".equals(item.status())
                        && !today.isBefore(item.startDate()) && today.isBefore(item.endDate()))
                .findFirst().orElse(null);
        PaymentSummary nextPayment = snapshot.payments().stream()
                .filter(item -> !"PAYE".equals(item.status()))
                .min(java.util.Comparator.comparing(PaymentSummary::dueDate)).orElse(null);
        HBox cards = new HBox(14,
                statCard("Chambre actuelle", activeReservation == null ? "Aucune"
                        : activeReservation.building() + " — " + activeReservation.roomNumber()),
                statCard("Prochain loyer", nextPayment == null ? "Aucun"
                        : nextPayment.expectedAmount() + " € — " + nextPayment.dueDate()),
                statCard("Signalements ouverts", String.valueOf(snapshot.incidents().stream()
                        .filter(item -> !List.of("RESOLU", "REJETE").contains(item.status())).count())));
        VBox announcements = new VBox(8,
                new Label("Informations de la résidence"),
                new Label("Consultez les annonces et contactez le gestionnaire pour toute question."));
        announcements.getStyleClass().add("stat-card");
        page.getChildren().setAll(new Label("Votre situation"), cards, announcements);
    }

    private VBox statCard(String title, String value) {
        VBox card = new VBox(8, new Label(title), new Label(value));
        card.getStyleClass().add("stat-card");
        card.getChildren().get(0).getStyleClass().add("muted-text");
        card.getChildren().get(1).getStyleClass().add("stat-value");
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    @FXML
    private void showRooms() {
        pageTitle.setText("Chambres disponibles");
        DatePicker start = new DatePicker(LocalDate.now().plusDays(1));
        DatePicker end = new DatePicker(LocalDate.now().plusMonths(1));
        Button search = new Button("Rechercher");
        Button reserve = new Button("Demander cette chambre");
        HBox controls = new HBox(10, new Label("Du"), start, new Label("au"), end, search, reserve);
        TableView<Room> table = new TableView<>();
        table.getColumns().setAll(
                column("Bâtiment", Room::building, 180),
                column("Chambre", Room::number, 100),
                column("Étage", Room::floor, 80),
                column("Type", Room::type, 110),
                column("Capacité", Room::capacity, 90),
                column("Prix mensuel", Room::monthlyPrice, 125),
                column("Description", Room::description, 260));
        Runnable reload = () -> UiTasks.run(
                () -> residenceService.getAvailableRooms(start.getValue(), end.getValue()),
                table.getItems()::setAll, "Recherche des disponibilités");
        search.setOnAction(event -> reload.run());
        reserve.setOnAction(event -> {
            Room selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez une chambre disponible.");
                return;
            }
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                    "Envoyer une demande pour la chambre " + selected.number() + " du "
                            + start.getValue() + " au " + end.getValue() + " ?");
            confirmation.setHeaderText("Demande de réservation");
            confirmation.showAndWait().filter(ButtonType.OK::equals).ifPresent(button ->
                    UiTasks.runAction(() -> residenceService.requestReservation(currentUserId(),
                                    selected.id(), start.getValue(), end.getValue()),
                            reload, "Demande de réservation"));
        });
        reload.run();
        showPage("Chambres disponibles", controls, table);
    }

    @FXML
    private void showReservations() {
        pageTitle.setText("Mes réservations");
        Button cancel = new Button("Annuler la demande");
        Button refresh = new Button("Actualiser");
        HBox controls = new HBox(10, cancel, refresh);
        TableView<Reservation> table = new TableView<>();
        table.getColumns().setAll(
                column("Bâtiment", Reservation::building, 170),
                column("Chambre", Reservation::roomNumber, 100),
                column("Début", Reservation::startDate, 120),
                column("Fin", Reservation::endDate, 120),
                column("Statut", Reservation::status, 130),
                column("Motif de refus", Reservation::rejectionReason, 240));
        long userId = currentUserId();
        Runnable reload = () -> UiTasks.run(() -> residenceService.getStudentReservations(userId),
                table.getItems()::setAll, "Chargement de vos réservations");
        cancel.setOnAction(event -> {
            Reservation selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez une réservation.");
                return;
            }
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                    "Annuler la réservation de la chambre " + selected.roomNumber() + " ?");
            confirmation.setHeaderText("Confirmation d'annulation");
            confirmation.showAndWait().filter(ButtonType.OK::equals).ifPresent(button ->
                    UiTasks.runAction(() -> residenceService.cancelStudentReservation(userId, selected.id()),
                            reload, "Annulation de la réservation"));
        });
        refresh.setOnAction(event -> reload.run());
        reload.run();
        showPage("Mes réservations", controls, table);
    }

    @FXML
    private void showIncidents() {
        pageTitle.setText("Mes signalements");
        long userId = currentUserId();
        TableView<Incident> table = new TableView<>();
        table.getColumns().setAll(
                column("Catégorie", Incident::category, 130),
                column("Chambre", Incident::roomNumber, 100),
                column("Priorité", Incident::priority, 100),
                column("Statut", Incident::status, 130),
                column("Description", Incident::description, 320),
                column("Créé le", Incident::createdAt, 180));
        ComboBox<String> category = new ComboBox<>();
        category.getItems().setAll("PLOMBERIE", "ELECTRICITE", "INTERNET",
                "SECURITE", "NETTOYAGE", "AUTRE");
        category.getSelectionModel().selectFirst();
        TextArea description = new TextArea();
        description.setPromptText("Décrivez le problème rencontré");
        description.setPrefRowCount(3);
        Button report = new Button("Envoyer le signalement");
        report.getStyleClass().add("primary-button");
        Button refresh = new Button("Actualiser");
        HBox formHeader = new HBox(10, new Label("Nouveau signalement"), category, report, refresh);
        VBox form = new VBox(8, formHeader, description);
        form.getStyleClass().add("stat-card");
        Runnable reload = () -> UiTasks.run(() -> residenceService.getStudentIncidents(userId),
                table.getItems()::setAll, "Chargement des incidents");
        report.setOnAction(event -> UiTasks.runAction(
                () -> residenceService.reportIncident(userId, category.getValue(), description.getText()),
                () -> {
                    description.clear();
                    reload.run();
                }, "Envoi du signalement"));
        refresh.setOnAction(event -> reload.run());
        reload.run();
        showPage("Mes signalements", form, table);
    }

    @FXML
    private void showPayments() {
        pageTitle.setText("Mes paiements");
        Button refresh = new Button("Actualiser");
        TableView<PaymentSummary> table = new TableView<>();
        table.getColumns().setAll(
                column("Période", PaymentSummary::period, 130),
                column("Montant dû", PaymentSummary::expectedAmount, 130),
                column("Montant payé", PaymentSummary::paidAmount, 130),
                column("Échéance", PaymentSummary::dueDate, 130),
                column("Statut", PaymentSummary::status, 130));
        long userId = currentUserId();
        refresh.setOnAction(event -> UiTasks.run(() -> residenceService.getStudentPayments(userId),
                table.getItems()::setAll, "Chargement de vos paiements"));
        refresh.fire();
        showPage("Mes paiements", new HBox(10, refresh), table);
    }

    @FXML
    private void showAnnouncements() {
        pageTitle.setText("Annonces de la résidence");
        Button refresh = new Button("Actualiser");
        TableView<Announcement> table = new TableView<>();
        table.getColumns().setAll(
                column("Titre", Announcement::title, 220),
                column("Message", Announcement::content, 500),
                column("Publié le", Announcement::publishedAt, 180));
        refresh.setOnAction(event -> UiTasks.run(() -> residenceService.getAnnouncements(true),
                table.getItems()::setAll, "Chargement des annonces"));
        refresh.fire();
        showPage("Annonces", new HBox(10, refresh), table);
    }

    @FXML
    private void showVisitors() {
        pageTitle.setText("Mes visiteurs");
        long userId = currentUserId();
        TextField visitorName = new TextField();
        visitorName.setPromptText("Nom du visiteur");
        TextField reason = new TextField();
        reason.setPromptText("Motif de la visite (facultatif)");
        Button register = new Button("Enregistrer l'entrée");
        register.getStyleClass().add("primary-button");
        Button checkOut = new Button("Enregistrer la sortie");
        Button refresh = new Button("Actualiser");
        HBox controls = new HBox(10, visitorName, reason, register, checkOut, refresh);
        HBox.setHgrow(visitorName, Priority.ALWAYS);
        HBox.setHgrow(reason, Priority.ALWAYS);
        TableView<Visitor> table = new TableView<>();
        table.getColumns().setAll(
                column("Visiteur", Visitor::visitorName, 200),
                column("Motif", Visitor::reason, 250),
                column("Entrée", Visitor::enteredAt, 190),
                column("Sortie", Visitor::exitedAt, 190));
        Runnable reload = () -> UiTasks.run(() -> residenceService.getStudentVisitors(userId),
                table.getItems()::setAll, "Chargement de vos visiteurs");
        register.setOnAction(event -> UiTasks.runAction(
                () -> residenceService.registerVisitor(userId, visitorName.getText(), reason.getText()),
                () -> {
                    visitorName.clear();
                    reason.clear();
                    reload.run();
                }, "Enregistrement du visiteur"));
        checkOut.setOnAction(event -> {
            Visitor selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un visiteur.");
                return;
            }
            if (selected.exitedAt() != null) {
                showMessage(Alert.AlertType.INFORMATION, "Ce visiteur a déjà été enregistré comme sorti.");
                return;
            }
            UiTasks.runAction(() -> residenceService.checkOutVisitor(userId, selected.id()),
                    reload, "Enregistrement de la sortie");
        });
        refresh.setOnAction(event -> reload.run());
        reload.run();
        showPage("Mes visiteurs", controls, table);
    }

    private <T, V> TableColumn<T, V> column(String title, Function<T, V> value, double width) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    private void showPage(String heading, Node controls, Node body) {
        VBox page = new VBox(14);
        page.getStyleClass().add("page-content");
        Label title = new Label(heading);
        title.getStyleClass().add("page-title");
        VBox.setVgrow(body, Priority.ALWAYS);
        page.getChildren().addAll(title, controls, body);
        contentPane.getChildren().setAll(page);
    }

    private long currentUserId() {
        return userSession.currentUser()
                .orElseThrow(() -> new IllegalStateException("Aucune session utilisateur active."))
                .id();
    }

    private void showMessage(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    @FXML
    private void logout() {
        userSession.signOut();
        try {
            navigator.showLogin();
        } catch (IOException exception) {
            LOGGER.error("Impossible d'afficher l'écran de connexion après déconnexion", exception);
            showMessage(Alert.AlertType.ERROR, "Impossible d'afficher l'écran de connexion.");
        }
    }

    @FXML
    private void changePassword() {
        PasswordChangeDialog.show(authService, userSession);
    }

    private record StudentSnapshot(List<Reservation> reservations, List<PaymentSummary> payments,
                                   List<Incident> incidents) {
    }
}
