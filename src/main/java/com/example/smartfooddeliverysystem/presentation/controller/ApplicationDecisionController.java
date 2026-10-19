package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

public class ApplicationDecisionController {
    @FXML private Label restaurantLabel;
    @FXML private Button closeButton;
    private boolean confirmed;
    public void setRestaurantName(String name) { restaurantLabel.setText(name); }
    public boolean isConfirmed() { return confirmed; }
    @FXML private void cancelAction() { ModalDialogs.close(closeButton); }
    @FXML private void confirmAction() { confirmed = true; ModalDialogs.close(closeButton); }
}
