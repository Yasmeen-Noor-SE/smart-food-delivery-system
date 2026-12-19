package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.*;
import com.example.smartfooddeliverysystem.presentation.util.*;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.service.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class ManagerApplicationStatusController {
    @FXML private Label statusTitle,restaurantName,submittedLabel,statusMessage,errorLabel;
    @FXML private Button refreshButton;
    private final RestaurantService access;
    private final SceneManager sceneManager;
    private final User manager;
    private boolean loading,active=true;
    private long revision;
    public ManagerApplicationStatusController(SceneManager sceneManager, User manager) {
        this(sceneManager, manager, new RestaurantService(new RestaurantRepository()));
    }

    public ManagerApplicationStatusController(SceneManager sceneManager, User manager, RestaurantService access) {
        this.sceneManager = sceneManager;
        this.manager = manager;
        this.access = access;
    }
    @FXML public void initialize() {
        refreshButton.sceneProperty().addListener((o,previous,scene)->{if(previous!=null && scene==null){active=false;revision++;}});
        statusMessage.managedProperty().bind(statusMessage.textProperty().isNotEmpty());
        statusMessage.visibleProperty().bind(statusMessage.managedProperty());
        errorLabel.managedProperty().bind(errorLabel.textProperty().isNotEmpty());errorLabel.visibleProperty().bind(errorLabel.managedProperty());
        refreshAction();
    }
    private boolean current(long request) {
        return active && request == revision && UserSession.getInstance().isCurrentUser(manager)
                && refreshButton.getScene() != null && refreshButton.getScene().getWindow() != null
                && refreshButton.getScene().getWindow().isShowing();
    }
    @FXML private void refreshAction() {
        if (loading || !active || !UserSession.getInstance().isCurrentUser(manager)) return;
        long request=++revision;loading=true;refreshButton.setDisable(true);errorLabel.setText("");
        UiTasks.run(()->access.application(manager),restaurant->{
            if(!current(request))return;loading=false;refreshButton.setDisable(false);
            restaurantName.setText(restaurant.getName());
            submittedLabel.setText(restaurant.getCreatedAt()==null?"Submission time unavailable":"Submitted "+new TimeDisplay(ApplicationTime.system()).orderDate(restaurant.getCreatedAt()));
            if(restaurant.getStatus()==RestaurantStatus.APPROVED){
                statusTitle.setText("Application approved");statusMessage.setText("Opening your workspace…");
                try { navigate("managerMain"); }
                catch(RuntimeException error){errorLabel.setText("Could not open your workspace. Use Refresh status to retry.");}
            }else if(restaurant.getStatus()==RestaurantStatus.REJECTED){
                statusTitle.setText("Application not approved");
                statusMessage.setText("Your restaurant cannot accept orders. Contact the administrator for more information.");
            }else{
                statusTitle.setText("Awaiting admin review");
                statusMessage.setText("Your restaurant can accept orders after approval. Use Refresh status to check for an update.");
            }
        },error->{if(!current(request))return;loading=false;refreshButton.setDisable(false);statusTitle.setText("Application status unavailable");errorLabel.setText("Could not load your application. Check your connection and use Refresh status to retry.");});
    }
    @FXML private void logoutAction() {
        try { sceneManager.logout();active=false;revision++; }
        catch(java.io.IOException error){errorLabel.setText("Could not open the login screen. Please retry logging out.");}
    }
    protected void navigate(String view) { sceneManager.loadView(view); }
}
