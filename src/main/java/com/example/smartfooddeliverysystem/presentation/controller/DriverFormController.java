package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.DriverService;
import com.example.smartfooddeliverysystem.service.dto.DriverDetailsRequest;
import com.example.smartfooddeliverysystem.service.exception.DriverValidationException;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.web.WebView;
import javafx.util.StringConverter;
import netscape.javascript.JSObject;

public class DriverFormController {
    @FXML private TextField firstName;
    @FXML private TextField lastName;
    @FXML private Label locationLabel;
    @FXML private WebView locationMap;
    @FXML private TextField phoneNumber;
    @FXML private Button saveButton;
    @FXML private TextField averageSpeedField;
    @FXML private ChoiceBox<VehicleType> vehicleTypeChoice;
    @FXML private Label validationLabel;
    private com.example.smartfooddeliverysystem.service.DeliveryWorkflowService delivery;
    private User admin;
    private Driver original;
    private Runnable onSaved;
    private Double latitude;
    private Double longitude;
    private boolean mapReady;
    private boolean saving;
    private final JavaBridge javaBridge = new JavaBridge();

    @FXML public void initialize() {
        vehicleTypeChoice.getItems().setAll(VehicleType.values());
        vehicleTypeChoice.setConverter(new StringConverter<>() {
            @Override public String toString(VehicleType type) { return type == null ? "" : type.getDisplayName(); }
            @Override public VehicleType fromString(String text) { throw new UnsupportedOperationException(); }
        });
        locationLabel.setText("Click the map to select the driver's base location.");
        validationLabel.setText("");
        locationMap.getEngine().getLoadWorker().stateProperty().addListener((obs, old, state) -> {
            if (state == Worker.State.SUCCEEDED) {
                ((JSObject) locationMap.getEngine().executeScript("window")).setMember("javaBridge", javaBridge);
                mapReady = true;
                showSavedLocation();
            } else if (state == Worker.State.FAILED) {
                validationLabel.setText("Map could not load. Close and reopen the form to retry.");
            }
        });
        locationMap.getEngine().load(getClass().getResource(
                "/com/example/smartfooddeliverysystem/map/map-picker.html").toExternalForm());
    }
    public void initializeData(com.example.smartfooddeliverysystem.service.DeliveryWorkflowService service, User admin, Driver driver, Runnable onSaved) {
        this.delivery = service;
        this.admin = admin;
        this.original = driver;
        this.onSaved = onSaved;
        if (driver != null) {
            String[] names = driver.getFullName().split("\\s+", 2);
            firstName.setText(names[0]);
            lastName.setText(names.length == 2 ? names[1] : "");
            phoneNumber.setText(driver.getPhoneNumber());
            averageSpeedField.setText(Double.toString(driver.getAverageSpeedKmh()));
            vehicleTypeChoice.setValue(driver.getVehicleType());
            latitude = driver.getBaseLatitude(); longitude = driver.getBaseLongitude();
            updateLocationLabel(); showSavedLocation();
        }
    }
    private void showSavedLocation() {
        if (mapReady && latitude != null && longitude != null) {
            try {
                locationMap.getEngine().executeScript("window.setSelectedLocation(" + latitude + "," + longitude + ")");
            } catch (RuntimeException error) {
                validationLabel.setText("Map unavailable. The saved location is kept; reopen the form to change it.");
            }
        }
    }
    public class JavaBridge {
        public void onLocationPicked(double lat, double lon) {
            Platform.runLater(() -> { latitude = lat; longitude = lon; updateLocationLabel(); });
        }
    }
    private void updateLocationLabel() {
        locationLabel.setText(String.format(java.util.Locale.ROOT, "Base: %.6f, %.6f", latitude, longitude));
    }
    @FXML private void saveAction() {
        if (saving) return;
        if (latitude == null || longitude == null) { validationLabel.setText("Select a location on the map."); return; }
        double speed;
        try { speed = Double.parseDouble(averageSpeedField.getText().trim()); }
        catch (NumberFormatException error) { validationLabel.setText("Enter a valid average speed in km/h."); return; }
        String name = (firstName.getText().trim() + " " + lastName.getText().trim()).trim();
        DriverDetailsRequest request = new DriverDetailsRequest(name, phoneNumber.getText(), latitude, longitude,
                speed, vehicleTypeChoice.getValue(), original == null ? DriverStatus.OFFLINE : original.getStatus());
        setSaving(true);
        validationLabel.setText("Saving...");
        UiTasks.run(() -> delivery.saveDriver(admin, original, request),
                saved -> {
                    setSaving(false);
                    if(saved.warning()!=null) {
                        Alert alert=new Alert(Alert.AlertType.WARNING,saved.warning());
                        alert.setHeaderText("Driver saved"); alert.initOwner(saveButton.getScene().getWindow()); alert.showAndWait();
                    }
                    onSaved.run();
                }, error -> {
                    setSaving(false);
                    validationLabel.setText(error instanceof DriverValidationException ? error.getMessage()
                            : "Unable to save the driver. Your entries have been kept. Please try again.");
                });
    }
    public boolean isSaving() { return saving; }
    private void setSaving(boolean value) {
        saving = value;
        saveButton.setDisable(value);
        firstName.setDisable(value); lastName.setDisable(value); phoneNumber.setDisable(value);
        averageSpeedField.setDisable(value); vehicleTypeChoice.setDisable(value); locationMap.setDisable(value);
    }
}
