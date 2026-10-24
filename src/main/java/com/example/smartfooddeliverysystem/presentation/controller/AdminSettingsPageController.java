package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.service.*;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.Map;

public class AdminSettingsPageController {
    @FXML private SchedulingSettingsController schedulingController;
    @FXML private VehicleRulesSettingsController vehiclesController;
    @FXML private AssignmentSettingsController assignmentController;
    @FXML private TabPane settingsTabs;
    @FXML private Button saveSettings,resetSettings;
    @FXML private Label settingsStatus;
    private FulfillmentSettingsService service;
    private DeliveryWorkflowService delivery;
    private User admin;
    private boolean busy,loaded;
    private record Snapshot(FulfillmentSettings scheduling,Map<VehicleType,DriverTypeRules> vehicles,AssignmentStrategyType strategy){}
    @FXML private void initialize(){
        saveSettings.setDisable(true);
        settingsTabs.getSelectionModel().selectedIndexProperty().addListener((o,a,b)->buttonTitle());
        buttonTitle();
    }
    private void buttonTitle(){saveSettings.setText(new String[]{"Save scheduling","Save vehicle rules","Save assignment"}[settingsTabs.getSelectionModel().getSelectedIndex()]);}
    public void initializeData(FulfillmentSettingsService service,DeliveryWorkflowService delivery,User admin){this.service=service;this.delivery=delivery;this.admin=admin;reload();}
    @FXML private void resetAction(){if(!busy)reload();}
    private void reload(){
        setBusy(true);loaded=false;settingsStatus.setText("Loading current settings...");
        UiTasks.run(()->new Snapshot(service.get(admin),service.getVehicleRules(admin),delivery.getStrategy(admin)),s->{
            schedulingController.display(s.scheduling());vehiclesController.display(s.vehicles());assignmentController.display(s.strategy());loaded=true;setBusy(false);settingsStatus.setText("Save applies to the selected tab. Reload restores all tabs.");
        },e->{setBusy(false);settingsStatus.setText(message(e));});
    }
    @FXML private void saveAction(){
        if(busy || !loaded)return;
        try {
            int selected=settingsTabs.getSelectionModel().getSelectedIndex();
            if(selected==0){FulfillmentSettings value=schedulingController.value();setBusy(true);UiTasks.run(()->service.save(admin,value),saved->{schedulingController.display(saved);success("Scheduling saved. New orders use these windows.");},this::failed);}
            else if(selected==1){var values=vehiclesController.value();setBusy(true);UiTasks.run(()->{
                var saved=service.saveVehicleRules(admin,values);
                String warning;
                try { warning=delivery.retryDispatch(admin); }
                catch(RuntimeException error){warning="Automatic assignment could not finish. Ready orders remain queued; use Refresh to retry.";}
                return new com.example.smartfooddeliverysystem.service.dto.DeliveryOperationResult<>(saved,warning);
            },result->{vehiclesController.display(result.value());success(result.warning()==null?"All vehicle rules saved. Waiting orders were checked for eligible drivers.":"All vehicle rules saved. "+result.warning());},this::failed);}
            else {var strategy=assignmentController.value();setBusy(true);UiTasks.run(()->delivery.setStrategy(admin,strategy),saved->{assignmentController.display(saved.value());success(saved.warning()==null?"Assignment strategy saved.":saved.warning());},this::failed);}
        }catch(NumberFormatException e){settingsStatus.setText("Enter valid numbers; lead times and item capacities must be whole numbers.");}
        catch(RuntimeException e){settingsStatus.setText(message(e));}
    }
    private void success(String text){setBusy(false);settingsStatus.setText(text);}
    private void failed(Throwable error){setBusy(false);settingsStatus.setText(message(error));}
    private void setBusy(boolean value){busy=value;settingsTabs.setDisable(value);resetSettings.setDisable(value);saveSettings.setDisable(value || !loaded);}
    private String message(Throwable error){return error instanceof IllegalArgumentException || error instanceof IllegalStateException?error.getMessage():"Could not access settings. Check the connection and apply migrations 007 and 008, then reload.";}
}
