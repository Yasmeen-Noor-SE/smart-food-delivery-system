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
    @FXML private Button refreshDriversButton;
    private com.example.smartfooddeliverysystem.service.DeliveryWorkflowService delivery;

    private DriverService driverService;
    private User admin;
    private long searchRevision;
    private boolean mutating;

    @FXML public void initialize() {
        driverCardsContainer.prefTileWidthProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(() -> {
            double available = driverCardsContainer.getWidth() - driverCardsContainer.getInsets().getLeft() - driverCardsContainer.getInsets().getRight();
            if (available <= 0) return 450.0;
            int columns = available >= 800 + driverCardsContainer.getHgap() ? 2 : 1;
            return Math.max(0,Math.floor((available - driverCardsContainer.getHgap() * (columns - 1)) / columns) - 1);
        },driverCardsContainer.widthProperty(),driverCardsContainer.insetsProperty(),driverCardsContainer.hgapProperty()));
        refreshDriversButton.setOnAction(event -> mutate(()->delivery.retryDispatch(admin), warning->{showWarning(warning);loadDrivers();}));
        addDriverButton.setOnAction(event -> openForm(null));
        searchDelay.setOnFinished(event -> loadDrivers());
        searchField.textProperty().addListener((obs, old, value) -> {
            searchRevision++;
            searchDelay.playFromStart();
        });
    }
    public void initializeData(DriverService service, User admin, com.example.smartfooddeliverysystem.service.DeliveryWorkflowService delivery) {
        this.driverService = service;
        this.admin = admin;
        this.delivery = delivery;
        loadDrivers();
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
                    controller.setOnRange(this::updateRange);
                    cards.add(card);
                }
                driverCardsContainer.getChildren().setAll(cards);
                resultsLabel.setText(drivers.isEmpty() ? (query.isBlank() ? "No drivers yet." : "No matching drivers.") : drivers.size() + (drivers.size() == 1 ? " driver" : " drivers"));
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
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/DriverDeactivateDialog.fxml"));
            Parent form = loader.load();
            ((Label)loader.getNamespace().get("driverNameLabel")).setText(driver.getFullName());
            loader.<ConfirmationDialogController>getController().initializeData("Deactivate this driver?",
                    "Past deliveries are kept. Busy drivers cannot be deactivated.", "Deactivate driver", () ->
                    mutate(() -> { driverService.deactivateDriver(admin,driver.getId(),driver.getVersion()); return null; }, ignored -> loadDrivers()));
            com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.create(searchField,form,"Deactivate driver",() -> false).showAndWait();
        } catch (IOException error) { showError("Unable to open the deactivation confirmation."); }
    }
    private void updateRange(Driver driver){
        try{
            FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/DriverRangeDialog.fxml"));Parent form=loader.load();
            DriverRangeController controller=loader.getController();
            controller.initializeData(driverService,admin,driver,this::loadDrivers);
            com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.create(searchField,form,"Update EV range",controller::isBusy).showAndWait();
        }catch(IOException e){showError("Unable to open the range form.");}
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
            Stage popup=com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.createAdaptive(searchField,form,driver==null?"Add driver":"Edit driver",controller::isSaving);
            controller.initializeData(delivery,admin,driver,()->{popup.close();loadDrivers();});
            popup.showAndWait();
        } catch (IOException error) { showError("Unable to open the driver form."); }
    }
    private <T> void mutate(Callable<T> action, Consumer<T> success) {
        if (mutating) return;
        mutating = true;
        searchRevision++;
        driverCardsContainer.setDisable(true);
        addDriverButton.setDisable(true);
        refreshDriversButton.setDisable(true);
        UiTasks.run(action, value -> { endMutation(); success.accept(value); }, error -> {
            endMutation(); showError(message(error)); loadDrivers();
        });
    }
    private void endMutation() {
        mutating = false;
        driverCardsContainer.setDisable(false);
        addDriverButton.setDisable(false);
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
