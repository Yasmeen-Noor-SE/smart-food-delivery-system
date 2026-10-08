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
        editButton.setDisable(busy);
        removeButton.setDisable(busy);
    }
    @FXML private void statusAction() {
        DriverStatus next = driver.getStatus() == DriverStatus.AVAILABLE ? DriverStatus.OFFLINE : DriverStatus.AVAILABLE;
        // Display the saved status until the backend confirms the change.
        ToggleStyles.applyDriverStatus(statusToggle, driver.getStatus());
        onStatusChange.accept(driver, next);
    }
    @FXML private void editAction() { onEdit.accept(driver); }
    @FXML private void removeAction() { onRemove.accept(driver); }
}
