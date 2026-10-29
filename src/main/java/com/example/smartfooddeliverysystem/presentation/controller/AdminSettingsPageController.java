package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;

import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.*;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.Map;
import java.util.EnumMap;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class AdminSettingsPageController {
    @FXML private TextField confirmationLeadField,preparationLeadField;
    @FXML private Label exampleConfirm,examplePrepare;
    @FXML private TextField limit11,limit12,limit13,limit21,limit22,limit23,limit31,limit32,limit33,limit41,limit42,limit43;
    @FXML private RadioButton nearestStrategy,fastestStrategy;
    private FulfillmentSettings savedScheduling;
    private Map<VehicleType,DriverTypeRules> savedVehicleRules;
    @FXML private TabPane settingsTabs;
    @FXML private Button saveSettings,resetSettings;
    @FXML private Label settingsStatus;
    private SettingsService service;
    private DeliveryService delivery;
    private User admin;
    private boolean busy,loaded;
    private record Snapshot(FulfillmentSettings scheduling,Map<VehicleType,DriverTypeRules> vehicles,AssignmentStrategyType strategy){}
    @FXML private void initialize(){
        confirmationLeadField.textProperty().addListener((o,a,b)->previewSchedule());
        preparationLeadField.textProperty().addListener((o,a,b)->previewSchedule());
        saveSettings.setDisable(true);
        settingsTabs.getSelectionModel().selectedIndexProperty().addListener((o,a,b)->buttonTitle());
        buttonTitle();
    }
    private void buttonTitle(){saveSettings.setText(new String[]{"Save scheduling","Save vehicle rules","Save assignment"}[settingsTabs.getSelectionModel().getSelectedIndex()]);}
    public void initializeData(SettingsService service,DeliveryService delivery,User admin){this.service=service;this.delivery=delivery;this.admin=admin;reload();}
    @FXML private void resetAction(){if(!busy)reload();}
    private void reload(){
        setBusy(true);loaded=false;settingsStatus.setText("Loading current settings...");
        UiTasks.run(()->new Snapshot(service.getFulfillment(admin),service.getVehicleRules(admin),delivery.getStrategy(admin)),s->{
            displayScheduling(s.scheduling());displayVehicles(s.vehicles());displayAssignment(s.strategy());loaded=true;setBusy(false);settingsStatus.setText("Save applies to the selected tab. Reload restores all tabs.");
        },e->{setBusy(false);settingsStatus.setText(message(e));});
    }
    @FXML private void saveAction(){
        if(busy || !loaded)return;
        try {
            int selected=settingsTabs.getSelectionModel().getSelectedIndex();
            if(selected==0){FulfillmentSettings value=schedulingValue();setBusy(true);UiTasks.run(()->service.saveFulfillment(admin,value),saved->{displayScheduling(saved);success("Scheduling saved. New orders use these windows.");},this::failed);}
            else if(selected==1){var values=vehicleValues();setBusy(true);UiTasks.run(()->{
                var saved=service.saveVehicleRules(admin,values);
                String warning;
                try { warning=delivery.retryDispatch(admin); }
                catch(RuntimeException error){warning="Automatic assignment could not finish. Ready orders remain queued; use Refresh to retry.";}
                return new com.example.smartfooddeliverysystem.service.dto.DeliveryOperationResult<>(saved,warning);
            },result->{displayVehicles(result.value());success(result.warning()==null?"All vehicle rules saved. Waiting orders were checked for eligible drivers.":"All vehicle rules saved. "+result.warning());},this::failed);}
            else {var strategy=assignmentValue();setBusy(true);UiTasks.run(()->delivery.setStrategy(admin,strategy),saved->{displayAssignment(saved.value());success(saved.warning()==null?"Assignment strategy saved.":saved.warning());},this::failed);}
        }catch(NumberFormatException e){settingsStatus.setText("Enter valid numbers; lead times and item capacities must be whole numbers.");}
        catch(RuntimeException e){settingsStatus.setText(message(e));}
    }
    private void success(String text){setBusy(false);settingsStatus.setText(text);}
    private void failed(Throwable error){setBusy(false);settingsStatus.setText(message(error));}
    private void setBusy(boolean value){busy=value;settingsTabs.setDisable(value);resetSettings.setDisable(value);saveSettings.setDisable(value || !loaded);}
    private String message(Throwable error){return error instanceof IllegalArgumentException || error instanceof IllegalStateException?error.getMessage():"Could not access settings. Check the connection and apply migrations 007 and 008, then reload.";}
    private void displayScheduling(FulfillmentSettings value){savedScheduling=value;confirmationLeadField.setText(""+value.confirmationLeadMinutes());preparationLeadField.setText(""+value.preparationLeadMinutes());}
    private FulfillmentSettings schedulingValue(){
        if(savedScheduling==null)throw new IllegalStateException("Reload settings first");
        return new FulfillmentSettings(Integer.parseInt(preparationLeadField.getText().trim()),Integer.parseInt(confirmationLeadField.getText().trim()),savedScheduling.version());
    }
    private void previewSchedule(){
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
    private TextField[][] vehicleFields(){return new TextField[][]{{limit11,limit12,limit13},{limit21,limit22,limit23},{limit31,limit32,limit33},{limit41,limit42,limit43}};}
    private void displayVehicles(Map<VehicleType,DriverTypeRules> values){
        savedVehicleRules=values;int i=0;
        for(VehicleType type:VehicleType.values()){
            DriverTypeRules rule=values.get(type);TextField[] row=vehicleFields()[i++];
            row[0].setText(rule.maxDeliveryKm()==null?"":rule.maxDeliveryKm().toString());row[1].setText(rule.maxTripKm()==null?"":rule.maxTripKm().toString());row[2].setText(""+rule.maxItemUnits());
        }
    }
    private Map<VehicleType,DriverTypeRules> vehicleValues(){
        if(savedVehicleRules==null)throw new IllegalStateException("Reload settings first");
        Map<VehicleType,DriverTypeRules> result=new EnumMap<>(VehicleType.class);int i=0;
        for(VehicleType type:VehicleType.values()){
            TextField[] row=vehicleFields()[i++];
            result.put(type,new DriverTypeRules(type,optionalDistance(row[0]),optionalDistance(row[1]),Integer.parseInt(row[2].getText().trim()),savedVehicleRules.get(type).version()));
        }
        return Map.copyOf(result);
    }
    private Double optionalDistance(TextField field){return field.getText().isBlank()?null:Double.valueOf(field.getText().trim());}
    private void displayAssignment(AssignmentStrategyType type){nearestStrategy.setSelected(type==AssignmentStrategyType.NEAREST);fastestStrategy.setSelected(type==AssignmentStrategyType.FASTEST);}
    private AssignmentStrategyType assignmentValue(){return fastestStrategy.isSelected()?AssignmentStrategyType.FASTEST:AssignmentStrategyType.NEAREST;}
}
