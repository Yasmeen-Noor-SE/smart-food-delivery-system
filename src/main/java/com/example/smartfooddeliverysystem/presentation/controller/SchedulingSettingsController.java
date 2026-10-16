package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class SchedulingSettingsController {
    @FXML private TextField confirmationLeadField,preparationLeadField;
    @FXML private Label exampleConfirm,examplePrepare;
    private FulfillmentSettings saved;
    @FXML private void initialize(){
        confirmationLeadField.textProperty().addListener((o,a,b)->preview());
        preparationLeadField.textProperty().addListener((o,a,b)->preview());
    }
    public void display(FulfillmentSettings value){saved=value;confirmationLeadField.setText(""+value.confirmationLeadMinutes());preparationLeadField.setText(""+value.preparationLeadMinutes());}
    public FulfillmentSettings value(){
        if(saved==null)throw new IllegalStateException("Reload settings first");
        return new FulfillmentSettings(Integer.parseInt(preparationLeadField.getText().trim()),Integer.parseInt(confirmationLeadField.getText().trim()),saved.version());
    }
    private void preview(){
        try {
            int confirm=Integer.parseInt(confirmationLeadField.getText().trim()),prep=Integer.parseInt(preparationLeadField.getText().trim());
            exampleConfirm.setText(exampleTime(confirm));
            examplePrepare.setText(exampleTime(prep));
        } catch(RuntimeException e){exampleConfirm.setText("—");examplePrepare.setText("—");}
    }
    private String exampleTime(int minutes){
        var delivery=LocalDateTime.of(2000,1,8,20,0);var opening=delivery.minusMinutes(minutes);
        long days=java.time.temporal.ChronoUnit.DAYS.between(opening.toLocalDate(),delivery.toLocalDate());
        return opening.format(DateTimeFormatter.ofPattern("h:mm a"))+(days==0?"":days==1?" (previous day)":" ("+days+" days earlier)");
    }
}
