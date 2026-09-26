package com.example.smartfooddeliverysystem.presentation.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;

import java.io.IOException;

public class AdminMainController {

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
}