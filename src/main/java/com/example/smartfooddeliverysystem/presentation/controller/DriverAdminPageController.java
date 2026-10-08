package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.DriverService;
import com.example.smartfooddeliverysystem.service.exception.DriverValidationException;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import javafx.animation.PauseTransition;
import javafx.util.Duration;
import javafx.fxml.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public class DriverAdminPageController {
    @FXML private Button addDriverButton;
    @FXML private TilePane driverCardsContainer;
    @FXML private TextField searchField;
    @FXML private Label resultsLabel;
    private final PauseTransition searchDelay = new PauseTransition(Duration.millis(300));
    @FXML private ChoiceBox<com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType> strategyChoice;
    @FXML private Button refreshDriversButton;
    private com.example.smartfooddeliverysystem.service.DeliveryWorkflowService delivery;
    private boolean loadingStrategy;
    private DriverService driverService;
    private User admin;
    private long searchRevision;
    private boolean mutating;

    @FXML public void initialize() {
        strategyChoice.getItems().setAll(com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType.values());
        strategyChoice.setConverter(new javafx.util.StringConverter<>() {
            public String toString(com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType type) {
                return type==null?"":type.getDisplayName();
            }
            public com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType fromString(String text) {
                throw new UnsupportedOperationException();
            }
        });
        strategyChoice.setDisable(true);
        strategyChoice.valueProperty().addListener((obs,old,value)->{
            if(loadingStrategy || value==null || delivery==null) return;
            mutate(()->delivery.setStrategy(admin,value), result->{
                showWarning(result.warning()); loadDrivers();
            });
        });
        refreshDriversButton.setOnAction(event -> mutate(()->delivery.retryDispatch(admin), warning->{showWarning(warning); loadDrivers(); loadStrategy();}));
        addDriverButton.setOnAction(event -> openForm(null));
        searchDelay.setOnFinished(event -> loadDrivers());
        searchField.textProperty().addListener((obs, old, value) -> {
            searchRevision++; // Invalidate any older query still running.
            searchDelay.playFromStart();
        });
    }
    public void initializeData(DriverService service, User admin, com.example.smartfooddeliverysystem.service.DeliveryWorkflowService delivery) {
        this.driverService = service;
        this.admin = admin;
        this.delivery = delivery;
        loadStrategy();
        loadDrivers();
    }
    private void loadStrategy() {
        strategyChoice.setDisable(true);
        UiTasks.run(()->delivery.getStrategy(admin), strategy->{
            loadingStrategy=true; strategyChoice.setValue(strategy); loadingStrategy=false;
            strategyChoice.setDisable(mutating);
        }, error->{ strategyChoice.setDisable(true); showError(message(error)); });
    }
    private void showWarning(String warning) { if(warning!=null) showError(warning); }
    private void loadDrivers() {
        if (driverService == null || mutating) return;
        long revision = ++searchRevision;
        String query = searchField.getText();
        resultsLabel.setText("Loading drivers...");
        UiTasks.run(() -> driverService.searchDrivers(admin, query), drivers -> {
            if (revision != searchRevision) return;
            try {
                List<Parent> cards = new ArrayList<>();
                for (Driver driver : drivers) {
                    FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/DriverCard.fxml"));
                    Parent card = loader.load();
                    DriverCardController controller = loader.getController();
                    controller.setData(driver, this::editDriver, this::removeDriver, this::changeStatus);
                    cards.add(card);
                }
                driverCardsContainer.getChildren().setAll(cards);
                resultsLabel.setText(drivers.isEmpty() ? (query.isBlank() ? "No drivers yet." : "No matching drivers.") : "");
            } catch (IOException error) { showError("Unable to display driver cards."); }
        }, error -> {
            if (revision != searchRevision) return;
            driverCardsContainer.getChildren().clear();
            resultsLabel.setText("Unable to load drivers. Change the search to retry.");
            showError(message(error));
        });
    }
    private void changeStatus(Driver driver, DriverStatus next) {
        mutate(() -> delivery.changeAvailability(admin, driver, next),
                result -> { showWarning(result.warning()); loadDrivers(); });
    }
    private void removeDriver(Driver driver) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Remove " + driver.getFullName() + "? Past order records will be kept.", ButtonType.CANCEL, ButtonType.OK);
        confirm.initOwner(searchField.getScene().getWindow());
        confirm.setTitle("Remove Driver");
        confirm.setHeaderText("Confirm driver removal");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        mutate(() -> { driverService.deactivateDriver(admin, driver.getId(), driver.getVersion()); return null; },
                ignored -> loadDrivers());
    }
    private void editDriver(Driver driver) {
        mutate(() -> driverService.getDriver(admin, driver.getId()), current -> {
            if (current.getStatus() == DriverStatus.BUSY) {
                showError("This driver is now busy and cannot be edited.");
                loadDrivers();
            } else openForm(current);
        });
    }
    private void openForm(Driver driver) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/DriverForm.fxml"));
            Parent form = loader.load();
            DriverFormController controller = loader.getController();
            Stage popup = new Stage();
            popup.initOwner(searchField.getScene().getWindow());
            popup.initModality(Modality.WINDOW_MODAL);
            popup.setTitle(driver == null ? "Add Driver" : "Edit Driver");
            popup.setScene(new Scene(form));
            popup.sizeToScene();
            popup.setResizable(false);
            controller.initializeData(delivery, admin, driver, () -> { popup.close(); loadDrivers(); });
            popup.setOnCloseRequest(event -> { if (controller.isSaving()) event.consume(); });
            popup.showAndWait();
        } catch (IOException error) { showError("Unable to open the driver form."); }
    }
    private <T> void mutate(Callable<T> action, Consumer<T> success) {
        if (mutating) return;
        mutating = true;
        searchRevision++;
        driverCardsContainer.setDisable(true);
        addDriverButton.setDisable(true);
        strategyChoice.setDisable(true);
        refreshDriversButton.setDisable(true);
        UiTasks.run(action, value -> { endMutation(); success.accept(value); }, error -> {
            endMutation(); showError(message(error)); loadDrivers(); loadStrategy();
        });
    }
    private void endMutation() {
        mutating = false;
        driverCardsContainer.setDisable(false);
        addDriverButton.setDisable(false);
        strategyChoice.setDisable(false);
        refreshDriversButton.setDisable(false);
    }
    private String message(Throwable error) {
        return error instanceof DriverValidationException ? error.getMessage() : "Unable to access drivers. Please try again.";
    }
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK);
        alert.setTitle("Drivers"); alert.setHeaderText(null);
        if (searchField.getScene() != null) alert.initOwner(searchField.getScene().getWindow());
        alert.showAndWait();
    }
}
