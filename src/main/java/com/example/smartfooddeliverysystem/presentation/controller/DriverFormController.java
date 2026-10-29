package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;

import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.dto.DriverDetailsRequest;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

public class DriverFormController {
    @FXML private TextField firstName;
    @FXML private TextField lastName;
    @FXML private Label locationLabel;
    @FXML private javafx.scene.layout.VBox evFields,formFields;
    @FXML private TextField remainingRangeField;
    @FXML private Label dialogTitle;
    @FXML private Button cancelButton;
    @FXML private TextField phoneNumber;
    @FXML private Button saveButton;
    @FXML private TextField averageSpeedField;
    @FXML private ChoiceBox<VehicleType> vehicleTypeChoice;
    @FXML private Label validationLabel;
    private com.example.smartfooddeliverysystem.service.DeliveryService delivery;
    private User admin;
    private Driver original;
    private Runnable onSaved;
    private Double latitude;
    private Double longitude;

    private boolean saving;


    @FXML public void initialize() {
        vehicleTypeChoice.getItems().setAll(VehicleType.values());
        vehicleTypeChoice.setConverter(new StringConverter<>() {
            @Override public String toString(VehicleType type) { return type == null ? "" : type.getDisplayName(); }
            @Override public VehicleType fromString(String text) { throw new UnsupportedOperationException(); }
        });
        locationLabel.setText("Choose the driver's base location.");
        validationLabel.setText("");
        vehicleTypeChoice.valueProperty().addListener((o,a,b)->showRange());
        vehicleTypeChoice.setValue(VehicleType.CAR);
    }
    private void showRange(){
        boolean ev=vehicleTypeChoice.getValue()==VehicleType.ELECTRIC_VEHICLE;
        evFields.setVisible(ev);evFields.setManaged(ev);
        remainingRangeField.setDisable(original!=null && original.getVehicleType()==VehicleType.ELECTRIC_VEHICLE);
        if(remainingRangeField.isDisabled())remainingRangeField.setPromptText("Use Update range on the driver card");
    }
    @FXML private void closeAction(){if(!saving)com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.close(saveButton);}
    @FXML private void locationAction(){
        if(saving)return;
        try{
            javafx.fxml.FXMLLoader loader=new javafx.fxml.FXMLLoader(getClass().getResource("/views/DriverLocationDialog.fxml"));
            javafx.scene.Parent content=loader.load();
            loader.<DriverLocationController>getController().initializeData(latitude,longitude,(lat,lng)->{latitude=lat;longitude=lng;updateLocationLabel();});
            com.example.smartfooddeliverysystem.presentation.util.ModalDialogs.create(saveButton,content,"Driver base location",()->false).showAndWait();
        }catch(java.io.IOException e){validationLabel.setText("Unable to open the location picker.");}
    }
    public void initializeData(com.example.smartfooddeliverysystem.service.DeliveryService service, User admin, Driver driver, Runnable onSaved) {
        this.delivery = service;
        this.admin = admin;
        this.original = driver;
        this.onSaved = onSaved;
        dialogTitle.setText(driver==null?"Add driver":"Edit driver");
        if (driver != null) {
            String[] names = driver.getFullName().split("\\s+", 2);
            firstName.setText(names[0]);
            lastName.setText(names.length == 2 ? names[1] : "");
            phoneNumber.setText(driver.getPhoneNumber());
            averageSpeedField.setText(Double.toString(driver.getAverageSpeedKmh()));
            vehicleTypeChoice.setValue(driver.getVehicleType());
            latitude = driver.getBaseLatitude(); longitude = driver.getBaseLongitude();
            remainingRangeField.setText(driver.getRemainingRangeKm()==null?"":driver.getRemainingRangeKm().toString());
            updateLocationLabel();
        }
        showRange();
    }
    private void updateLocationLabel() {
        locationLabel.setText(String.format(java.util.Locale.ROOT, "Base: %.6f, %.6f", latitude, longitude));
    }
    @FXML private void saveAction() {
        if (saving) return;
        if (latitude == null || longitude == null) { validationLabel.setText("Select a location on the map."); return; }
        double speed;Double range;
        try {
            speed = Double.parseDouble(averageSpeedField.getText().trim());
            range=vehicleTypeChoice.getValue()!=VehicleType.ELECTRIC_VEHICLE || remainingRangeField.getText().isBlank()?null:Double.valueOf(remainingRangeField.getText().trim());
        }
        catch (NumberFormatException error) { validationLabel.setText("Enter valid numbers for speed and remaining range."); return; }
        String name = (firstName.getText().trim() + " " + lastName.getText().trim()).trim();
        DriverDetailsRequest request = new DriverDetailsRequest(name, phoneNumber.getText(), latitude, longitude,
                speed, vehicleTypeChoice.getValue(), original == null || original.getVehicleType()!=vehicleTypeChoice.getValue() ? DriverStatus.OFFLINE : original.getStatus(),range);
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
                    validationLabel.setText(error instanceof IllegalArgumentException ? error.getMessage()
                            : "Unable to save the driver. Your entries have been kept. Please try again.");
                });
    }
    public boolean isSaving() { return saving; }
    private void setSaving(boolean value) {
        saving = value;
        saveButton.setDisable(value);
        firstName.setDisable(value); lastName.setDisable(value); phoneNumber.setDisable(value);
        averageSpeedField.setDisable(value); vehicleTypeChoice.setDisable(value);formFields.setDisable(value);cancelButton.setDisable(value);
    }
}
