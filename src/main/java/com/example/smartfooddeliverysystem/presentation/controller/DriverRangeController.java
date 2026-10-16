package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.DriverService;
import com.example.smartfooddeliverysystem.service.exception.DriverValidationException;
import com.example.smartfooddeliverysystem.presentation.util.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class DriverRangeController {
    @FXML private Label dialogMessage,dialogStatus,currentRangeLabel;
    @FXML private TextField newRangeField;
    @FXML private Button submitButton,cancelButton;
    private DriverService service;
    private User admin;
    private Driver driver;
    private Runnable saved;
    private boolean busy;
    public void initializeData(DriverService service,User admin,Driver driver,Runnable saved){
        this.service=service;this.admin=admin;this.driver=driver;this.saved=saved;
        dialogMessage.setText(driver.getFullName()+" · Electric vehicle");
        currentRangeLabel.setText(driver.getRemainingRangeKm()==null?"Current estimate: not recorded":String.format("Current estimate: %.1f km",driver.getRemainingRangeKm()));
    }
    public boolean isBusy(){return busy;}
    @FXML private void closeAction(){if(!busy)ModalDialogs.close(submitButton);}
    @FXML private void submitAction(){
        if(busy)return;
        try {
            double range=Double.parseDouble(newRangeField.getText().trim());
            if(!Double.isFinite(range)||range<0)throw new IllegalArgumentException("Enter a finite, nonnegative range in kilometres.");
            setBusy(true);dialogStatus.setText("Saving range...");
            UiTasks.run(()->service.updateRemainingRange(admin,driver.getId(),driver.getVersion(),range),result->{setBusy(false);closeAction();saved.run();},error->{setBusy(false);dialogStatus.setText(error instanceof DriverValidationException?error.getMessage():"Could not save range. Refresh drivers and retry.");});
        }catch(IllegalArgumentException e){dialogStatus.setText("Enter a finite, nonnegative range in kilometres.");}
    }
    private void setBusy(boolean value){busy=value;newRangeField.setDisable(value);submitButton.setDisable(value);cancelButton.setDisable(value);}
}
