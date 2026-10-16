package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.presentation.util.ToggleStyles;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class DriverCardController {
    @FXML private Label driverLocation;
    @FXML private Label driverName;
    @FXML private Label driverPhone;
    @FXML private Label driverVehicle;
    @FXML private Label driverSpeed;
    @FXML private ToggleButton statusToggle;
    @FXML private Button editButton;
    @FXML private Button removeButton;
    @FXML private javafx.scene.layout.VBox rangePanel;
    @FXML private Label remainingRangeLabel,availabilityHint;
    @FXML private Button rangeButton;
    private Consumer<Driver> onRange;
    public void setOnRange(Consumer<Driver> action){onRange=action;}
    private Driver driver;
    private Consumer<Driver> onEdit;
    private Consumer<Driver> onRemove;
    private BiConsumer<Driver, DriverStatus> onStatusChange;

    public void setData(Driver driver, Consumer<Driver> onEdit, Consumer<Driver> onRemove,
                        BiConsumer<Driver, DriverStatus> onStatusChange) {
        this.driver = driver;
        this.onEdit = onEdit;
        this.onRemove = onRemove;
        this.onStatusChange = onStatusChange;
        driverName.setText(driver.getFullName());
        driverPhone.setText(driver.getPhoneNumber());
        driverLocation.setText(String.format(java.util.Locale.ROOT, "Current: %.6f, %.6f\nBase: %.6f, %.6f", driver.getLatitude(), driver.getLongitude(), driver.getBaseLatitude(), driver.getBaseLongitude()));
        driverVehicle.setText(driver.getVehicleType().getDisplayName());
        driverSpeed.setText(String.format(java.util.Locale.ROOT, "Average speed: %.1f km/h", driver.getAverageSpeedKmh()));
        ToggleStyles.applyDriverStatus(statusToggle, driver.getStatus());
        boolean busy = driver.getStatus() == DriverStatus.BUSY;
        boolean ev=driver.getVehicleType()==VehicleType.ELECTRIC_VEHICLE;
        rangePanel.setVisible(ev);rangePanel.setManaged(ev);rangeButton.setVisible(ev);rangeButton.setManaged(ev);rangeButton.setDisable(busy);
        remainingRangeLabel.setText(driver.getRemainingRangeKm()==null?"Not recorded":String.format("%.1f km",driver.getRemainingRangeKm()));
        boolean unavailable=ev && (driver.getRemainingRangeKm()==null || driver.getRemainingRangeKm()<=0);
        statusToggle.setDisable(busy || unavailable);
        availabilityHint.setText(busy?"Assigned to an active delivery.":unavailable?"Set a positive range before making this EV Available.":"Available drivers may receive an assignment immediately.");
        editButton.setDisable(busy);
        removeButton.setDisable(busy);
    }
    @FXML private void statusAction() {
        DriverStatus next = driver.getStatus() == DriverStatus.AVAILABLE ? DriverStatus.OFFLINE : DriverStatus.AVAILABLE;
        ToggleStyles.applyDriverStatus(statusToggle, driver.getStatus());
        onStatusChange.accept(driver, next);
    }
    @FXML private void rangeAction(){if(onRange!=null)onRange.accept(driver);}
    @FXML private void editAction() { onEdit.accept(driver); }
    @FXML private void removeAction() { onRemove.accept(driver); }
}
