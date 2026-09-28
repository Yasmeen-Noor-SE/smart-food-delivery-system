package com.example.smartfooddeliverysystem.presentation.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;

import java.io.IOException;
import java.io.UncheckedIOException;

public class managerMainController {

    @FXML
    private BorderPane contentPane;

    @FXML
    private Button restaurantMenu;

    @FXML
    public void initialize() {
        loadMenuItems(); // land on the menu page by default
    }

    @FXML
    void restaurantAction(ActionEvent event) {
        loadMenuItems();
    }

    private void loadMenuItems() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/MenuItems.fxml"));
            contentPane.setCenter(loader.load());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load the menu view", e);
        }
    }
}