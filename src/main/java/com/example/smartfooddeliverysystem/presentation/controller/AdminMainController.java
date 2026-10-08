package com.example.smartfooddeliverysystem.presentation.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;

import java.io.IOException;

public class AdminMainController {

    @FXML
    private Button driversBtn;

    @FXML
    private BorderPane contentPane;

    @FXML
    private Button pendingApplications;

    @FXML
    public void initialize() {
        loadPendingApplications(); // show this by default when the admin lands here
    }

    @FXML
    void pendingApplicationsAction(ActionEvent event) {
        loadPendingApplications();
    }

    private void loadPendingApplications() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/views/PendingApplications.fxml")
            );
            contentPane.setCenter(loader.load());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    void loadDrivers(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/DriversAdminPage.fxml"));
            javafx.scene.Parent page = loader.load();
            DriverAdminPageController controller = loader.getController();
            controller.initializeData(new com.example.smartfooddeliverysystem.service.DriverService(
                    new com.example.smartfooddeliverysystem.repository.DriverRepositoryPostgres()),
                    com.example.smartfooddeliverysystem.presentation.UserSession.getCurrentUser(),
                    com.example.smartfooddeliverysystem.presentation.DeliveryServices.createWorkflow());
            contentPane.setCenter(page);
        } catch (IOException error) {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                    "Unable to open the drivers page. Please try again.");
            alert.setHeaderText(null);
            alert.showAndWait();
        }
    }
}