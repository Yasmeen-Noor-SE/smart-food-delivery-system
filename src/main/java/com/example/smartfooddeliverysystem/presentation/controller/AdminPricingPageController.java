package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.service.SettingsService;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.math.BigDecimal;
import java.time.LocalTime;

public class AdminPricingPageController {
    @FXML private TextField baseFeeField,distanceRateField,peakStartField,peakEndField,peakMultiplierField,expressFeeField,freeDeliveryThresholdField;
    @FXML private CheckBox peakEnabled,expressEnabled,freeDeliveryEnabled;
    @FXML private Button saveButton,resetButton;
    @FXML private Label settingsStatusLabel,freeDeliveryPreviewLabel,peakExampleLabel;
    @FXML private VBox settingsContainer;
    private SettingsService service;private User actor;private PricingSettings saved;private boolean busy;
    public void initializeData(SettingsService service,User actor){this.service=service;this.actor=actor;reload();}
    @FXML private void initialize(){
        settingsStatusLabel.visibleProperty().bind(settingsStatusLabel.textProperty().isNotEmpty());
        settingsStatusLabel.managedProperty().bind(settingsStatusLabel.visibleProperty());
        freeDeliveryThresholdField.textProperty().addListener((o,a,b)->freeDeliveryPreviewLabel.setText("Free standard delivery on food orders of $"+b+" or more."));
        peakMultiplierField.textProperty().addListener((o,a,b)-> {
            try { peakExampleLabel.setText("Example: a $4.00 standard charge becomes $"+new BigDecimal("4").multiply(new BigDecimal(b)).setScale(2,java.math.RoundingMode.HALF_UP)+" during peak hours."); }
            catch(RuntimeException ignored){peakExampleLabel.setText("Enter a multiplier between 1 and 10.");}
        });
        saveButton.setDisable(true);resetButton.setDisable(true);
    }
    @FXML private void resetAction(){if(!busy)reload();}
    private void reload(){
        setBusy(true);settingsStatusLabel.setText("Loading pricing settings...");
        UiTasks.run(()->service.getPricing(actor),v->{saved=v;display(v);setBusy(false);settingsStatusLabel.setText("");},e->{setBusy(false);saveButton.setDisable(true);settingsStatusLabel.setText(message(e));});
    }
    @FXML private void saveAction(){
        if(busy || saved==null)return;
        try {
            PricingSettings value=new PricingSettings(new BigDecimal(baseFeeField.getText().trim()),new BigDecimal(distanceRateField.getText().trim()),peakEnabled.isSelected(),
                LocalTime.parse(peakStartField.getText().trim()),LocalTime.parse(peakEndField.getText().trim()),new BigDecimal(peakMultiplierField.getText().trim()),
                expressEnabled.isSelected(),new BigDecimal(expressFeeField.getText().trim()),freeDeliveryEnabled.isSelected(),new BigDecimal(freeDeliveryThresholdField.getText().trim()),saved.version());
            setBusy(true);settingsStatusLabel.setText("Saving...");
            UiTasks.run(()->service.savePricing(actor,value),v->{saved=v;display(v);setBusy(false);settingsStatusLabel.setText("Settings saved. New quotes use these prices.");},e->{setBusy(false);settingsStatusLabel.setText(message(e));});
        }catch(java.time.format.DateTimeParseException e){settingsStatusLabel.setText("Enter peak hours as HH:mm, for example 18:00.");}
        catch(NumberFormatException e){settingsStatusLabel.setText("Enter valid numbers in all price fields.");}
        catch(RuntimeException e){settingsStatusLabel.setText(message(e));}
    }
    private void display(PricingSettings s){
        baseFeeField.setText(s.baseFee().toPlainString());distanceRateField.setText(s.ratePerKm().toPlainString());
        peakEnabled.setSelected(s.peakEnabled());peakStartField.setText(s.peakStart().toString());peakEndField.setText(s.peakEnd().toString());peakMultiplierField.setText(s.peakMultiplier().toPlainString());
        expressEnabled.setSelected(s.expressEnabled());expressFeeField.setText(s.expressSurcharge().toPlainString());
        freeDeliveryEnabled.setSelected(s.freeDeliveryEnabled());freeDeliveryThresholdField.setText(s.freeDeliveryThreshold().toPlainString());
    }
    private void setBusy(boolean value){busy=value;settingsContainer.setDisable(value);saveButton.setDisable(value);resetButton.setDisable(value);}
    private String message(Throwable e){return e instanceof IllegalArgumentException || e instanceof IllegalStateException?e.getMessage():"Could not access pricing settings. Check the connection and migration 006, then reload.";}
}
