package fr.homestudent.controller;

import fr.homestudent.model.Building;
import fr.homestudent.model.BuildingOccupancy;
import fr.homestudent.model.Announcement;
import fr.homestudent.model.Incident;
import fr.homestudent.model.IncidentCategoryCount;
import fr.homestudent.model.ManagerStats;
import fr.homestudent.model.PaymentSummary;
import fr.homestudent.model.Reservation;
import fr.homestudent.model.Room;
import fr.homestudent.model.StudentSummary;
import fr.homestudent.model.Technician;
import fr.homestudent.model.Visitor;
import fr.homestudent.service.AuthService;
import fr.homestudent.service.ResidenceService;
import fr.homestudent.util.Navigator;
import fr.homestudent.util.CsvExporter;
import fr.homestudent.util.UiTasks;
import fr.homestudent.util.UserSession;
import javafx.concurrent.ScheduledService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.geometry.Insets;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

public class ManagerDashboardController {
    private static final Logger LOGGER = LoggerFactory.getLogger(ManagerDashboardController.class);
    private final AuthService authService;
    private final ResidenceService residenceService;
    private final UserSession userSession;
    private final Navigator navigator;
    private final ScheduledService<ManagerStats> notificationPoll = new ScheduledService<>() {
        @Override
        protected Task<ManagerStats> createTask() {
            return new Task<>() {
                @Override
                protected ManagerStats call() {
                    return residenceService.getManagerStats();
                }
            };
        }
    };

    @FXML
    private Label userLabel;
    @FXML
    private Label pageTitle;
    @FXML
    private Label notificationLabel;
    @FXML
    private StackPane contentPane;

    public ManagerDashboardController(AuthService authService, ResidenceService residenceService,
                                      UserSession userSession, Navigator navigator) {
        this.authService = authService;
        this.residenceService = residenceService;
        this.userSession = userSession;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        userLabel.setText(userSession.currentUser().map(user -> user.email()).orElse(""));
        notificationPoll.setPeriod(Duration.seconds(30));
        notificationPoll.setOnSucceeded(event -> notificationLabel.setText(
                "Incidents ouverts : " + notificationPoll.getValue().openIncidents()));
        notificationPoll.setOnFailed(event ->
                LOGGER.error("Actualisation des notifications impossible", notificationPoll.getException()));
        notificationPoll.start();
        showDashboard();
    }

    @FXML
    private void showDashboard() {
        pageTitle.setText("Tableau de bord gestionnaire");
        VBox page = new VBox(18);
        page.getStyleClass().add("dashboard-content");
        page.getChildren().add(new Label("Vue d'ensemble"));
        contentPane.getChildren().setAll(page);
        UiTasks.run(() -> new DashboardSnapshot(residenceService.getManagerStats(),
                        residenceService.getOccupancyByBuilding(),
                        residenceService.getIncidentsByCategory()),
                snapshot -> renderDashboard(page, snapshot), "Chargement du tableau de bord");
    }

    private void renderDashboard(VBox page, DashboardSnapshot snapshot) {
        ManagerStats stats = snapshot.stats();
        HBox cards = new HBox(14,
                statCard("Chambres libres", String.valueOf(stats.freeRooms())),
                statCard("Chambres occupées", String.valueOf(stats.occupiedRooms())),
                statCard("En maintenance", String.valueOf(stats.maintenanceRooms())),
                statCard("Réservations en attente", String.valueOf(stats.pendingReservations())),
                statCard("Incidents ouverts", String.valueOf(stats.openIncidents())),
                statCard("Occupation", String.format(Locale.FRANCE, "%.1f %%", stats.occupancyRate())));
        cards.setFillHeight(true);

        CategoryAxis buildingAxis = new CategoryAxis();
        buildingAxis.setLabel("Bâtiment");
        NumberAxis roomAxis = new NumberAxis();
        roomAxis.setLabel("Chambres");
        BarChart<String, Number> occupancyChart = new BarChart<>(buildingAxis, roomAxis);
        occupancyChart.setTitle("Occupation par bâtiment");
        XYChart.Series<String, Number> occupied = new XYChart.Series<>();
        occupied.setName("Occupées");
        XYChart.Series<String, Number> total = new XYChart.Series<>();
        total.setName("Total");
        for (BuildingOccupancy building : snapshot.occupancy()) {
            occupied.getData().add(new XYChart.Data<>(building.building(), building.occupiedRooms()));
            total.getData().add(new XYChart.Data<>(building.building(), building.totalRooms()));
        }
        occupancyChart.getData().setAll(occupied, total);
        occupancyChart.setMinHeight(300);

        PieChart incidentChart = new PieChart();
        incidentChart.setTitle("Incidents ouverts par catégorie");
        for (IncidentCategoryCount category : snapshot.incidents()) {
            incidentChart.getData().add(new PieChart.Data(category.category(), category.count()));
        }
        if (incidentChart.getData().isEmpty()) {
            incidentChart.setTitle("Aucun incident ouvert");
        }
        incidentChart.setMinHeight(300);
        HBox charts = new HBox(18, occupancyChart, incidentChart);
        HBox.setHgrow(occupancyChart, Priority.ALWAYS);
        HBox.setHgrow(incidentChart, Priority.ALWAYS);
        page.getChildren().setAll(new Label("Vue d'ensemble"), cards, charts);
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
        pageTitle.setText("Gestion des chambres");
        TextField search = new TextField();
        search.setPromptText("Rechercher par bâtiment, numéro ou type");
        ComboBox<String> statusFilter = new ComboBox<>();
        statusFilter.getItems().setAll("Tous les statuts", "LIBRE", "OCCUPEE", "MAINTENANCE");
        statusFilter.getSelectionModel().selectFirst();
        ComboBox<String> typeFilter = new ComboBox<>();
        typeFilter.getItems().setAll("Tous les types", "SIMPLE", "DOUBLE", "STUDIO");
        typeFilter.getSelectionModel().selectFirst();
        ComboBox<String> buildingFilter = new ComboBox<>();
        buildingFilter.getItems().add("Tous les bâtiments");
        buildingFilter.getSelectionModel().selectFirst();
        Button add = new Button("Ajouter une chambre");
        add.getStyleClass().add("primary-button");
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        Button edit = new Button("Modifier");
        Button delete = new Button("Supprimer");
        HBox actions = new HBox(10, add, edit, delete, refresh, export,
                buildingFilter, statusFilter, typeFilter, search);
        HBox.setHgrow(search, Priority.ALWAYS);

        TableView<Room> table = new TableView<>();
        table.getColumns().setAll(
                column("Bâtiment", Room::building, 170),
                column("Numéro", Room::number, 90),
                column("Étage", Room::floor, 70),
                column("Type", Room::type, 100),
                column("Capacité", Room::capacity, 90),
                column("Loyer / mois", Room::monthlyPrice, 115),
                column("Statut", Room::status, 110));
        javafx.collections.ObservableList<Room> roomSource =
                javafx.collections.FXCollections.observableArrayList();
        javafx.collections.transformation.FilteredList<Room> filtered =
                new javafx.collections.transformation.FilteredList<>(roomSource);
        table.setItems(filtered);
        Runnable applyFilter = () -> {
            String query = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
            String status = statusFilter.getValue();
            String type = typeFilter.getValue();
            String building = buildingFilter.getValue();
            filtered.setPredicate(room -> (query.isEmpty()
                    || (room.building() + " " + room.number() + " " + room.type())
                    .toLowerCase(Locale.ROOT).contains(query))
                    && ("Tous les statuts".equals(status) || room.status().equals(status))
                    && ("Tous les types".equals(type) || room.type().equals(type))
                    && ("Tous les bâtiments".equals(building) || room.building().equals(building)));
        };
        search.textProperty().addListener((observable, oldValue, newValue) -> applyFilter.run());
        statusFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilter.run());
        typeFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilter.run());
        buildingFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilter.run());
        Runnable reload = () -> UiTasks.run(residenceService::getRooms, values -> {
            roomSource.setAll(values);
            List<String> buildings = values.stream().map(Room::building).distinct().sorted().toList();
            buildingFilter.getItems().setAll("Tous les bâtiments");
            buildingFilter.getItems().addAll(buildings);
            buildingFilter.getSelectionModel().selectFirst();
            applyFilter.run();
        }, "Chargement des chambres");
        add.setOnAction(event -> loadBuildingsAndEdit(null, reload));
        edit.setOnAction(event -> {
            Room selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez une chambre à modifier.");
                return;
            }
            loadBuildingsAndEdit(selected, reload);
        });
        delete.setOnAction(event -> {
            Room selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez une chambre à supprimer.");
                return;
            }
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                    "Supprimer la chambre " + selected.number() + " ? Cette action est définitive.");
            confirmation.setHeaderText("Confirmation de suppression");
            confirmation.showAndWait().filter(ButtonType.OK::equals).ifPresent(button ->
                    UiTasks.runAction(() -> residenceService.deleteRoom(selected.id()), reload,
                            "Suppression de la chambre"));
        });
        refresh.setOnAction(event -> reload.run());
        export.setOnAction(event -> exportCsv(table, "chambres.csv",
                List.of("Bâtiment", "Numéro", "Étage", "Type", "Capacité",
                        "Loyer mensuel", "Statut", "Description"),
                room -> Arrays.asList(room.building(), room.number(), room.floor(), room.type(),
                        room.capacity(), room.monthlyPrice(), room.status(), room.description())));
        reload.run();
        showPage("Gestion des chambres", actions, table);
    }

    private void loadBuildingsAndEdit(Room room, Runnable onSaved) {
        UiTasks.run(residenceService::getBuildings,
                buildings -> roomDialog(room, buildings).ifPresent(value ->
                        UiTasks.runAction(() -> residenceService.saveRoom(value), onSaved,
                                "Enregistrement de la chambre")),
                "Chargement des bâtiments");
    }

    private Optional<Room> roomDialog(Room existing, List<Building> buildings) {
        if (buildings.isEmpty()) {
            showMessage(Alert.AlertType.WARNING, "Créez d'abord un bâtiment dans la base de données.");
            return Optional.empty();
        }
        Dialog<Room> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Nouvelle chambre" : "Modifier la chambre");
        dialog.setHeaderText("Informations de la chambre");
        ButtonType save = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        ComboBox<Building> building = new ComboBox<>();
        building.getItems().setAll(buildings);
        TextField number = new TextField(existing == null ? "" : existing.number());
        TextField floor = new TextField(existing == null ? "0" : String.valueOf(existing.floor()));
        ComboBox<String> type = new ComboBox<>();
        type.getItems().setAll("SIMPLE", "DOUBLE", "STUDIO");
        TextField capacity = new TextField(existing == null ? "1" : String.valueOf(existing.capacity()));
        TextField price = new TextField(existing == null ? "" : existing.monthlyPrice().toPlainString());
        ComboBox<String> status = new ComboBox<>();
        status.getItems().setAll("LIBRE", "MAINTENANCE");
        TextField description = new TextField(existing == null ? "" : existing.description());
        if (existing == null) {
            building.getSelectionModel().selectFirst();
            type.getSelectionModel().selectFirst();
            status.getSelectionModel().selectFirst();
        } else {
            buildings.stream().filter(value -> value.id() == existing.buildingId())
                    .findFirst().ifPresent(building::setValue);
            type.setValue(existing.type());
            if ("OCCUPEE".equals(existing.status())) {
                status.getItems().add("OCCUPEE");
            }
            status.setValue(existing.status());
            if ("OCCUPEE".equals(existing.status())) {
                status.setDisable(true);
            }
        }
        GridPane fields = new GridPane();
        fields.setHgap(12);
        fields.setVgap(10);
        fields.setPadding(new Insets(16));
        fields.addRow(0, new Label("Bâtiment"), building);
        fields.addRow(1, new Label("Numéro"), number);
        fields.addRow(2, new Label("Étage"), floor);
        fields.addRow(3, new Label("Type"), type);
        fields.addRow(4, new Label("Capacité"), capacity);
        fields.addRow(5, new Label("Prix mensuel"), price);
        fields.addRow(6, new Label("Statut"), status);
        fields.addRow(7, new Label("Description"), description);
        dialog.getDialogPane().setContent(fields);
        dialog.setResultConverter(button -> {
            if (!save.equals(button)) {
                return null;
            }
            try {
                Building selectedBuilding = building.getValue();
                if (selectedBuilding == null || number.getText().isBlank()) {
                    throw new IllegalArgumentException("Le bâtiment et le numéro sont obligatoires.");
                }
                return new Room(existing == null ? 0 : existing.id(), selectedBuilding.id(),
                        selectedBuilding.name(), number.getText().trim(),
                        Integer.parseInt(floor.getText().trim()), type.getValue(),
                        Integer.parseInt(capacity.getText().trim()),
                        new BigDecimal(price.getText().trim().replace(',', '.')),
                        existing != null && "OCCUPEE".equals(existing.status())
                                ? existing.status() : status.getValue(),
                        description.getText().trim());
            } catch (NumberFormatException exception) {
                showMessage(Alert.AlertType.WARNING, "L'étage, la capacité et le prix doivent être numériques.");
                return null;
            } catch (IllegalArgumentException exception) {
                showMessage(Alert.AlertType.WARNING, exception.getMessage());
                return null;
            }
        });
        return dialog.showAndWait();
    }

    @FXML
    private void showReservations() {
        pageTitle.setText("Gestion des réservations");
        TextField search = new TextField();
        search.setPromptText("Rechercher par étudiant, chambre ou bâtiment");
        ComboBox<String> status = new ComboBox<>();
        status.getItems().setAll("Tous les statuts", "EN_ATTENTE", "CONFIRMEE",
                "REFUSEE", "ANNULEE", "TERMINEE");
        status.getSelectionModel().selectFirst();
        javafx.scene.control.DatePicker periodStart = new javafx.scene.control.DatePicker();
        javafx.scene.control.DatePicker periodEnd = new javafx.scene.control.DatePicker();
        Button accept = new Button("Accepter");
        Button reject = new Button("Refuser");
        Button cancel = new Button("Annuler");
        accept.setDisable(true);
        reject.setDisable(true);
        cancel.setDisable(true);
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        HBox actions = new HBox(10, accept, reject, cancel, refresh, export, status,
                new Label("Du"), periodStart, new Label("au"), periodEnd, search);
        HBox.setHgrow(search, Priority.ALWAYS);

        TableView<Reservation> table = new TableView<>();
        table.getColumns().setAll(
                column("Étudiant", Reservation::studentName, 150),
                column("E-mail", Reservation::studentEmail, 180),
                column("Bâtiment", Reservation::building, 150),
                column("Chambre", Reservation::roomNumber, 90),
                column("Début", Reservation::startDate, 105),
                column("Fin", Reservation::endDate, 105),
                column("Places", Reservation::occupants, 70),
                column("Statut", Reservation::status, 115));
        javafx.collections.ObservableList<Reservation> reservationSource =
                javafx.collections.FXCollections.observableArrayList();
        javafx.collections.transformation.FilteredList<Reservation> filtered =
                new javafx.collections.transformation.FilteredList<>(reservationSource);
        table.setItems(filtered);
        table.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, selected) -> {
            boolean pending = selected != null && "EN_ATTENTE".equals(selected.status());
            accept.setDisable(!pending);
            reject.setDisable(!pending);
            cancel.setDisable(selected == null || !("EN_ATTENTE".equals(selected.status())
                    || "CONFIRMEE".equals(selected.status())));
        });
        Runnable applyFilter = () -> {
            String query = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
            String selectedStatus = status.getValue();
            java.time.LocalDate start = periodStart.getValue();
            java.time.LocalDate end = periodEnd.getValue();
            filtered.setPredicate(item -> (query.isEmpty()
                    || (item.studentName() + " " + item.studentEmail() + " " + item.roomNumber()
                    + " " + item.building()).toLowerCase(Locale.ROOT).contains(query))
                    && ("Tous les statuts".equals(selectedStatus) || item.status().equals(selectedStatus))
                    && (start == null || !item.endDate().isBefore(start))
                    && (end == null || !item.startDate().isAfter(end)));
        };
        search.textProperty().addListener((observable, oldValue, newValue) -> applyFilter.run());
        status.valueProperty().addListener((observable, oldValue, newValue) -> applyFilter.run());
        periodStart.valueProperty().addListener((observable, oldValue, newValue) -> applyFilter.run());
        periodEnd.valueProperty().addListener((observable, oldValue, newValue) -> applyFilter.run());
        Runnable reload = () -> UiTasks.run(residenceService::getReservations, values -> {
            reservationSource.setAll(values);
            applyFilter.run();
        }, "Chargement des réservations");
        accept.setOnAction(event -> updateSelectedReservation(table, reload, "accept"));
        reject.setOnAction(event -> updateSelectedReservation(table, reload, "reject"));
        cancel.setOnAction(event -> updateSelectedReservation(table, reload, "cancel"));
        refresh.setOnAction(event -> reload.run());
        export.setOnAction(event -> exportCsv(table, "reservations.csv",
                List.of("Étudiant", "E-mail", "Bâtiment", "Chambre", "Début", "Fin",
                        "Occupants", "Statut", "Motif refus"),
                item -> Arrays.asList(item.studentName(), item.studentEmail(), item.building(),
                        item.roomNumber(), item.startDate(), item.endDate(), item.occupants(),
                        item.status(), item.rejectionReason())));
        table.setRowFactory(view -> {
            javafx.scene.control.TableRow<Reservation> row = new javafx.scene.control.TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    Reservation reservation = row.getItem();
                    showMessage(Alert.AlertType.INFORMATION, "Motif de refus : "
                            + (reservation.rejectionReason() == null ? "—" : reservation.rejectionReason()));
                }
            });
            return row;
        });
        reload.run();
        showPage("Réservations", actions, table);
    }

    private void updateSelectedReservation(TableView<Reservation> table, Runnable reload, String action) {
        Reservation selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showMessage(Alert.AlertType.INFORMATION, "Sélectionnez une réservation.");
            return;
        }
        if (("accept".equals(action) || "reject".equals(action))
                && !"EN_ATTENTE".equals(selected.status())) {
            showMessage(Alert.AlertType.INFORMATION,
                    "Seule une réservation en attente peut être acceptée ou refusée.");
            return;
        }
        if ("reject".equals(action)) {
            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle("Refuser la réservation");
            dialog.setHeaderText("Indiquez le motif du refus");
            dialog.setContentText("Motif :");
            dialog.showAndWait().ifPresent(reason -> UiTasks.runAction(
                    () -> residenceService.rejectReservation(selected, reason), reload,
                    "Refus de la réservation"));
        } else if ("accept".equals(action)) {
            UiTasks.runAction(() -> residenceService.acceptReservation(selected), reload,
                    "Acceptation de la réservation");
        } else {
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                    "Annuler la réservation de " + selected.studentName() + " ?");
            confirmation.setHeaderText("Confirmer l'annulation");
            confirmation.showAndWait().filter(ButtonType.OK::equals).ifPresent(button ->
                    UiTasks.runAction(() -> residenceService.cancelReservation(selected), reload,
                            "Annulation de la réservation"));
        }
    }

    @FXML
    private void showIncidents() {
        pageTitle.setText("Signalements et incidents");
        Button detail = new Button("Détails");
        Button update = new Button("Mettre à jour le statut");
        Button assign = new Button("Assigner");
        Button comment = new Button("Ajouter un commentaire");
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        ComboBox<String> status = new ComboBox<>();
        status.getItems().setAll("NOUVEAU", "PRIS_EN_CHARGE", "EN_COURS", "RESOLU", "REJETE");
        ComboBox<Technician> technician = new ComboBox<>();
        HBox actions = new HBox(10, detail, comment, technician, assign, status, update, refresh, export);
        TableView<Incident> table = new TableView<>();
        table.getColumns().setAll(
                column("Priorité", Incident::priority, 100),
                column("Catégorie", Incident::category, 120),
                column("Étudiant", Incident::studentName, 160),
                column("Bâtiment", Incident::building, 160),
                column("Chambre", Incident::roomNumber, 90),
                column("Créé le", Incident::createdAt, 170),
                column("Technicien", Incident::technicianName, 150),
                column("Statut", Incident::status, 130));
        table.setRowFactory(view -> new javafx.scene.control.TableRow<>() {
            @Override
            protected void updateItem(Incident item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().remove("critical-incident");
                if (!empty && item != null && "CRITIQUE".equals(item.priority())) {
                    getStyleClass().add("critical-incident");
                }
            }
        });
        Runnable reload = () -> UiTasks.run(residenceService::getIncidents,
                table.getItems()::setAll, "Chargement des incidents");
        UiTasks.run(residenceService::getTechnicians, values -> technician.getItems().setAll(values),
                "Chargement des techniciens");
        detail.setOnAction(event -> {
            Incident selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un incident.");
            } else {
                showMessage(Alert.AlertType.INFORMATION, selected.studentName() + " — "
                        + selected.building() + ", chambre " + selected.roomNumber()
                        + "\nCatégorie : " + selected.category() + "\nPriorité : " + selected.priority()
                        + "\nTechnicien : " + (selected.technicianName() == null
                        ? "Non assigné" : selected.technicianName())
                        + "\n\n" + selected.description());
            }
        });
        comment.setOnAction(event -> {
            Incident selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un incident.");
                return;
            }
            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle("Commentaire d'incident");
            dialog.setHeaderText("Ajouter une note au suivi");
            dialog.setContentText("Commentaire :");
            dialog.showAndWait().ifPresent(value -> UiTasks.runAction(
                    () -> residenceService.addIncidentComment(selected.id(), currentUserId(), value),
                    () -> showMessage(Alert.AlertType.INFORMATION, "Commentaire ajouté."),
                    "Ajout du commentaire"));
        });
        assign.setOnAction(event -> {
            Incident selected = table.getSelectionModel().getSelectedItem();
            Technician selectedTechnician = technician.getValue();
            if (selected == null || selectedTechnician == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un incident et un technicien.");
                return;
            }
            UiTasks.runAction(() -> residenceService.assignIncident(
                            selected.id(), selectedTechnician.id()), reload, "Assignation de l'incident");
        });
        update.setOnAction(event -> {
            Incident selected = table.getSelectionModel().getSelectedItem();
            if (selected == null || status.getValue() == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un incident et un statut.");
                return;
            }
            UiTasks.runAction(() -> residenceService.updateIncidentStatus(selected.id(), status.getValue()),
                    reload, "Mise à jour de l'incident");
        });
        refresh.setOnAction(event -> reload.run());
        export.setOnAction(event -> exportCsv(table, "incidents.csv",
                List.of("Priorité", "Catégorie", "Étudiant", "Bâtiment", "Chambre",
                        "Créé le", "Technicien", "Statut", "Description"),
                item -> Arrays.asList(item.priority(), item.category(), item.studentName(),
                        item.building(), item.roomNumber(), item.createdAt(), item.technicianName(),
                        item.status(), item.description())));
        reload.run();
        showPage("Incidents", actions, table);
    }

    @FXML
    private void showStudents() {
        pageTitle.setText("Étudiants et résidents");
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        Button approve = new Button("Approuver");
        Button reject = new Button("Refuser");
        Button toggleActive = new Button("Activer / désactiver");
        TableView<StudentSummary> table = new TableView<>();
        table.getColumns().setAll(
                column("Prénom", StudentSummary::firstName, 130),
                column("Nom", StudentSummary::lastName, 150),
                column("E-mail", StudentSummary::email, 220),
                column("Chambre actuelle", StudentSummary::roomNumber, 150),
                column("Approbation", StudentSummary::approvalStatus, 140),
                column("Actif", StudentSummary::active, 80));
        Runnable reload = () -> UiTasks.run(residenceService::getStudents,
                table.getItems()::setAll, "Chargement des étudiants");
        refresh.setOnAction(event -> reload.run());
        approve.setOnAction(event -> {
            StudentSummary selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez une inscription.");
                return;
            }
            UiTasks.runAction(() -> residenceService.approveStudent(selected.userId()),
                    reload, "Approbation de l'inscription");
        });
        reject.setOnAction(event -> {
            StudentSummary selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez une inscription.");
                return;
            }
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                    "Refuser l'inscription de " + selected.fullName() + " ?");
            confirmation.setHeaderText("Confirmer le refus");
            confirmation.showAndWait().filter(ButtonType.OK::equals).ifPresent(button ->
                    UiTasks.runAction(() -> residenceService.rejectStudent(selected.userId()),
                            reload, "Refus de l'inscription"));
        });
        toggleActive.setOnAction(event -> {
            StudentSummary selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un étudiant.");
                return;
            }
            UiTasks.runAction(() -> residenceService.setStudentActive(
                            selected.userId(), !selected.active()),
                    reload, "Modification du compte étudiant");
        });
        approve.disableProperty().bind(table.getSelectionModel().selectedItemProperty()
                .isNull());
        approve.setTooltip(new javafx.scene.control.Tooltip(
                "Une inscription peut être approuvée uniquement si elle est en attente."));
        refresh.fire();
        export.setOnAction(event -> exportCsv(table, "etudiants.csv",
                List.of("Prénom", "Nom", "E-mail", "Chambre", "Approbation", "Actif"),
                item -> Arrays.asList(item.firstName(), item.lastName(), item.email(),
                        item.roomNumber(), item.approvalStatus(), item.active())));
        showPage("Résidents", new HBox(10, approve, reject, toggleActive, refresh, export), table);
    }

    @FXML
    private void showPayments() {
        pageTitle.setText("Paiements et loyers");
        Button record = new Button("Enregistrer un paiement");
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        TableView<PaymentSummary> table = new TableView<>();
        table.getColumns().setAll(
                column("Étudiant", PaymentSummary::studentName, 170),
                column("Période", PaymentSummary::period, 100),
                column("Montant dû", PaymentSummary::expectedAmount, 120),
                column("Montant payé", PaymentSummary::paidAmount, 120),
                column("Échéance", PaymentSummary::dueDate, 120),
                column("Statut", PaymentSummary::status, 120));
        Runnable reload = () -> UiTasks.run(residenceService::getAllPayments,
                table.getItems()::setAll, "Chargement des paiements");
        record.setOnAction(event -> {
            PaymentSummary selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un paiement.");
                return;
            }
            TextInputDialog dialog = new TextInputDialog(selected.paidAmount().toPlainString());
            dialog.setTitle("Enregistrer un paiement");
            dialog.setHeaderText("Saisir le montant total encaissé pour " + selected.studentName()
                    + " — " + selected.period());
            dialog.setContentText("Montant (maximum " + selected.expectedAmount() + " €) :");
            dialog.showAndWait().ifPresent(value -> {
                try {
                    BigDecimal amount = new BigDecimal(value.trim().replace(',', '.'));
                    UiTasks.runAction(() -> residenceService.recordPayment(selected.id(), amount),
                            reload, "Enregistrement du paiement");
                } catch (NumberFormatException exception) {
                    showMessage(Alert.AlertType.WARNING, "Saisissez un montant numérique valide.");
                }
            });
        });
        refresh.setOnAction(event -> reload.run());
        reload.run();
        export.setOnAction(event -> exportCsv(table, "paiements.csv",
                List.of("Étudiant", "Période", "Montant dû", "Montant payé", "Échéance", "Statut"),
                item -> Arrays.asList(item.studentName(), item.period(), item.expectedAmount(),
                        item.paidAmount(), item.dueDate(), item.status())));
        showPage("Paiements", new HBox(10, record, refresh, export), table);
    }

    @FXML
    private void showBuildings() {
        pageTitle.setText("Bâtiments");
        Button add = new Button("Ajouter");
        Button edit = new Button("Modifier");
        Button toggle = new Button("Activer / désactiver");
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        TableView<Building> table = new TableView<>();
        table.getColumns().setAll(
                column("Nom", Building::name, 180),
                column("Adresse", Building::address, 300),
                column("Étages", Building::floors, 90),
                column("Actif", Building::active, 90));
        Runnable reload = () -> UiTasks.run(residenceService::getAllBuildings,
                table.getItems()::setAll, "Chargement des bâtiments");
        add.setOnAction(event -> buildingDialog(null).ifPresent(value ->
                UiTasks.runAction(() -> residenceService.saveBuilding(value), reload,
                        "Enregistrement du bâtiment")));
        edit.setOnAction(event -> {
            Building selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un bâtiment à modifier.");
                return;
            }
            buildingDialog(selected).ifPresent(value ->
                    UiTasks.runAction(() -> residenceService.saveBuilding(value), reload,
                            "Modification du bâtiment"));
        });
        toggle.setOnAction(event -> {
            Building selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un bâtiment.");
                return;
            }
            Building changed = new Building(selected.id(), selected.name(), selected.address(),
                    selected.floors(), !selected.active());
            UiTasks.runAction(() -> residenceService.saveBuilding(changed), reload,
                    "Modification du bâtiment");
        });
        refresh.setOnAction(event -> reload.run());
        reload.run();
        export.setOnAction(event -> exportCsv(table, "batiments.csv",
                List.of("Nom", "Adresse", "Étages", "Actif"),
                item -> Arrays.asList(item.name(), item.address(), item.floors(), item.active())));
        showPage("Bâtiments", new HBox(10, add, edit, toggle, refresh, export), table);
    }

    private Optional<Building> buildingDialog(Building existing) {
        Dialog<Building> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Nouveau bâtiment" : "Modifier le bâtiment");
        dialog.setHeaderText("Informations du bâtiment");
        ButtonType save = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        TextField name = new TextField(existing == null ? "" : existing.name());
        TextField address = new TextField(existing == null ? "" : existing.address());
        TextField floors = new TextField(existing == null ? "1" : String.valueOf(existing.floors()));
        GridPane fields = new GridPane();
        fields.setHgap(12);
        fields.setVgap(10);
        fields.setPadding(new Insets(16));
        fields.addRow(0, new Label("Nom"), name);
        fields.addRow(1, new Label("Adresse"), address);
        fields.addRow(2, new Label("Nombre d'étages"), floors);
        dialog.getDialogPane().setContent(fields);
        dialog.setResultConverter(button -> {
            if (!save.equals(button)) {
                return null;
            }
            try {
                return new Building(existing == null ? 0 : existing.id(), name.getText().trim(),
                        address.getText().trim(), Integer.parseInt(floors.getText().trim()),
                        existing == null || existing.active());
            } catch (NumberFormatException exception) {
                showMessage(Alert.AlertType.WARNING, "Le nombre d'étages doit être un entier.");
                return null;
            }
        });
        return dialog.showAndWait();
    }

    @FXML
    private void showTechnicians() {
        pageTitle.setText("Techniciens et maintenance");
        Button add = new Button("Ajouter un technicien");
        Button toggle = new Button("Activer / désactiver");
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        TableView<Technician> table = new TableView<>();
        table.getColumns().setAll(
                column("Nom", Technician::fullName, 220),
                column("Spécialité", Technician::specialty, 220),
                column("Actif", Technician::active, 90));
        Runnable reload = () -> UiTasks.run(residenceService::getAllTechnicians,
                table.getItems()::setAll, "Chargement des techniciens");
        add.setOnAction(event -> technicianDialog().ifPresent(value ->
                UiTasks.runAction(() -> residenceService.saveTechnician(
                                value.firstName(), value.lastName(), value.specialty()),
                        reload, "Enregistrement du technicien")));
        toggle.setOnAction(event -> {
            Technician selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un technicien.");
                return;
            }
            UiTasks.runAction(() -> residenceService.setTechnicianActive(
                            selected.id(), !selected.active()),
                    reload, "Modification du technicien");
        });
        refresh.setOnAction(event -> reload.run());
        reload.run();
        export.setOnAction(event -> exportCsv(table, "techniciens.csv",
                List.of("Nom", "Spécialité", "Actif"),
                item -> Arrays.asList(item.fullName(), item.specialty(), item.active())));
        showPage("Techniciens", new HBox(10, add, toggle, refresh, export), table);
    }

    private Optional<TechnicianDetails> technicianDialog() {
        Dialog<TechnicianDetails> dialog = new Dialog<>();
        dialog.setTitle("Ajouter un technicien");
        dialog.setHeaderText("Informations du technicien");
        ButtonType save = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        TextField firstName = new TextField();
        TextField lastName = new TextField();
        TextField specialty = new TextField();
        GridPane fields = new GridPane();
        fields.setHgap(12);
        fields.setVgap(10);
        fields.setPadding(new Insets(16));
        fields.addRow(0, new Label("Prénom"), firstName);
        fields.addRow(1, new Label("Nom"), lastName);
        fields.addRow(2, new Label("Spécialité"), specialty);
        dialog.getDialogPane().setContent(fields);
        dialog.setResultConverter(button -> save.equals(button)
                ? new TechnicianDetails(firstName.getText(), lastName.getText(), specialty.getText()) : null);
        return dialog.showAndWait();
    }

    @FXML
    private void showAnnouncements() {
        pageTitle.setText("Annonces");
        Button add = new Button("Nouvelle annonce");
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        TableView<Announcement> table = new TableView<>();
        table.getColumns().setAll(
                column("Titre", Announcement::title, 220),
                column("Contenu", Announcement::content, 420),
                column("Publiée", Announcement::published, 100),
                column("Date de publication", Announcement::publishedAt, 180));
        Runnable reload = () -> UiTasks.run(() -> residenceService.getAnnouncements(false),
                table.getItems()::setAll, "Chargement des annonces");
        add.setOnAction(event -> announcementDialog().ifPresent(value ->
                UiTasks.runAction(() -> residenceService.saveAnnouncement(currentUserId(),
                                value.title(), value.content(), value.publish()),
                        reload, "Enregistrement de l'annonce")));
        refresh.setOnAction(event -> reload.run());
        reload.run();
        export.setOnAction(event -> exportCsv(table, "annonces.csv",
                List.of("Titre", "Contenu", "Publiée", "Date de publication"),
                item -> Arrays.asList(item.title(), item.content(), item.published(), item.publishedAt())));
        showPage("Annonces", new HBox(10, add, refresh, export), table);
    }

    private Optional<AnnouncementDraft> announcementDialog() {
        Dialog<AnnouncementDraft> dialog = new Dialog<>();
        dialog.setTitle("Nouvelle annonce");
        dialog.setHeaderText("Rédigez une annonce pour les résidents");
        ButtonType save = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        TextField title = new TextField();
        TextArea content = new TextArea();
        content.setPrefRowCount(5);
        content.setWrapText(true);
        CheckBox publish = new CheckBox("Publier immédiatement");
        GridPane fields = new GridPane();
        fields.setHgap(12);
        fields.setVgap(10);
        fields.setPadding(new Insets(16));
        fields.addRow(0, new Label("Titre"), title);
        fields.addRow(1, new Label("Contenu"), content);
        fields.add(publish, 1, 2);
        dialog.getDialogPane().setContent(fields);
        dialog.setResultConverter(button -> save.equals(button)
                ? new AnnouncementDraft(title.getText(), content.getText(), publish.isSelected()) : null);
        return dialog.showAndWait();
    }

    @FXML
    private void showVisitors() {
        pageTitle.setText("Registre des visiteurs");
        Button checkOut = new Button("Enregistrer la sortie");
        Button refresh = new Button("Actualiser");
        Button export = new Button("Exporter CSV");
        TableView<Visitor> table = new TableView<>();
        table.getColumns().setAll(
                column("Étudiant", Visitor::studentName, 180),
                column("Visiteur", Visitor::visitorName, 180),
                column("Motif", Visitor::reason, 220),
                column("Entrée", Visitor::enteredAt, 180),
                column("Sortie", Visitor::exitedAt, 180));
        Runnable reload = () -> UiTasks.run(residenceService::getVisitors,
                table.getItems()::setAll, "Chargement du registre des visiteurs");
        checkOut.setOnAction(event -> {
            Visitor selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showMessage(Alert.AlertType.INFORMATION, "Sélectionnez un visiteur.");
                return;
            }
            UiTasks.runAction(() -> residenceService.checkOutVisitorByManager(selected.id()),
                    reload, "Enregistrement de la sortie");
        });
        refresh.setOnAction(event -> reload.run());
        reload.run();
        export.setOnAction(event -> exportCsv(table, "visiteurs.csv",
                List.of("Étudiant", "Visiteur", "Motif", "Entrée", "Sortie"),
                item -> Arrays.asList(item.studentName(), item.visitorName(), item.reason(),
                        item.enteredAt(), item.exitedAt())));
        showPage("Visiteurs", new HBox(10, checkOut, refresh, export), table);
    }

    private <T> void exportCsv(TableView<T> table, String defaultName, List<String> headers,
                               java.util.function.Function<T, List<?>> rowMapper) {
        Window owner = pageTitle.getScene().getWindow();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exporter les données");
        chooser.setInitialFileName(defaultName);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fichier CSV", "*.csv"));
        java.io.File file = chooser.showSaveDialog(owner);
        if (file == null) {
            return;
        }
        List<List<?>> rows = new ArrayList<>();
        for (T item : table.getItems()) {
            rows.add(rowMapper.apply(item));
        }
        Path destination = file.toPath();
        UiTasks.runAction(() -> {
            try {
                CsvExporter.write(destination, headers, rows);
            } catch (IOException exception) {
                throw new fr.homestudent.service.ServiceException(
                        "L'export CSV n'a pas pu être écrit.", exception);
            }
        }, () -> showMessage(Alert.AlertType.INFORMATION, "Export enregistré dans : " + destination),
                "Export CSV");
    }

    private long currentUserId() {
        return userSession.currentUser()
                .orElseThrow(() -> new IllegalStateException("Aucune session utilisateur active."))
                .id();
    }

    private <T, V> TableColumn<T, V> column(String title, Function<T, V> value, double width) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    private void showPage(String heading, Node actions, Node body) {
        VBox page = new VBox(14);
        page.getStyleClass().add("page-content");
        Label title = new Label(heading);
        title.getStyleClass().add("page-title");
        VBox.setVgrow(body, Priority.ALWAYS);
        page.getChildren().addAll(title, actions, body);
        contentPane.getChildren().setAll(page);
    }

    private void showMessage(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    @FXML
    private void logout() {
        notificationPoll.cancel();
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

    private record DashboardSnapshot(ManagerStats stats, List<BuildingOccupancy> occupancy,
                                     List<IncidentCategoryCount> incidents) {
    }

    private record TechnicianDetails(String firstName, String lastName, String specialty) {
    }

    private record AnnouncementDraft(String title, String content, boolean publish) {
    }
}
