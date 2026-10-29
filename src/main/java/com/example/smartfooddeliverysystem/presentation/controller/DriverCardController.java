package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;

import com.example.smartfooddeliverysystem.model.driver.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class DriverCardController {
    @FXML private Label driverLocation;
    @FXML private javafx.scene.shape.SVGPath vehicleIcon;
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
        driverName.setTooltip(new Tooltip(driver.getFullName()));
        vehicleIcon.setContent(switch(driver.getVehicleType()) {
            case BICYCLE -> "M6 14 A4 4 0 1 0 6 22 A4 4 0 1 0 6 14 M20 14 A4 4 0 1 0 20 22 A4 4 0 1 0 20 14 M6 18 L10 8 L16 18 H6 M10 8 H18 L20 18 M16 5 H20 M8 6 H12";
            case MOTORCYCLE -> "M5 17 A3 3 0 1 0 5 23 A3 3 0 1 0 5 17 M20 17 A3 3 0 1 0 20 23 A3 3 0 1 0 20 17 M5 20 H15 L19 7 H15 M8 13 H13 M9 13 L6 20 M19 7 H22";
            default -> "M3 15 V11 L6 5 H18 L21 11 V19 H18 V16 H6 V19 H3 Z M3 11 H21 M7 13 H8 M16 13 H17";
        });
        driverPhone.setText(driver.getPhoneNumber());
        driverLocation.setText(String.format(java.util.Locale.ROOT, "Current: %.6f, %.6f\nBase: %.6f, %.6f", driver.getLatitude(), driver.getLongitude(), driver.getBaseLatitude(), driver.getBaseLongitude()));
        driverVehicle.setText(driver.getVehicleType().getDisplayName());
        driverSpeed.setText(String.format(java.util.Locale.ROOT, "%.1f km/h", driver.getAverageSpeedKmh()));
        applyDriverStatus(driver.getStatus());
        boolean busy = driver.getStatus() == DriverStatus.BUSY;
        boolean ev=driver.getVehicleType()==VehicleType.ELECTRIC_VEHICLE;
        rangePanel.setVisible(ev);rangePanel.setManaged(ev);rangeButton.setVisible(ev);rangeButton.setManaged(ev);rangeButton.setDisable(busy);
        remainingRangeLabel.setText(driver.getRemainingRangeKm()==null?"Not recorded":String.format(java.util.Locale.ROOT,"%.1f km",driver.getRemainingRangeKm()));
        boolean unavailable=ev && (driver.getRemainingRangeKm()==null || driver.getRemainingRangeKm()<=0);
        statusToggle.setDisable(busy || unavailable);
        availabilityHint.setText(busy?"Assigned to an active delivery.":unavailable?"Set a positive range before making this EV Available.":"Available drivers may receive an assignment immediately.");
        editButton.setDisable(busy);
        removeButton.setDisable(busy);
    }
    @FXML private void statusAction() {
        DriverStatus next = driver.getStatus() == DriverStatus.AVAILABLE ? DriverStatus.OFFLINE : DriverStatus.AVAILABLE;
        applyDriverStatus(driver.getStatus());
        onStatusChange.accept(driver, next);
    }
    @FXML private void rangeAction(){if(onRange!=null)onRange.accept(driver);}
    @FXML private void editAction() { onEdit.accept(driver); }
    @FXML private void removeAction() { onRemove.accept(driver); }
    private void applyDriverStatus(DriverStatus status) {
        if (!statusToggle.getStyleClass().contains("driver-status")) statusToggle.getStyleClass().add("driver-status");
        statusToggle.setText(status.name());
        statusToggle.setSelected(status == DriverStatus.AVAILABLE);
        statusToggle.setDisable(status == DriverStatus.BUSY);
        for (DriverStatus value
                : DriverStatus.values()) {
            statusToggle.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass(
                    value.name().toLowerCase(java.util.Locale.ROOT)), value == status);
        }
    }
}
