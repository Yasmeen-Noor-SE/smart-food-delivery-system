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
    private Button OrdersPage;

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

    @FXML
    void OrdersPageAction(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ManagerOrdersPage.fxml"));
            javafx.scene.Parent view = loader.load();
            ManagerOrdersPageController controller = loader.getController();
            controller.initializeData(new com.example.smartfooddeliverysystem.service.OrderService(
                    new com.example.smartfooddeliverysystem.repository.OrderRepositoryPostgres(),
                    new com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres(),
                    new com.example.smartfooddeliverysystem.repository.MenuItemRepositoryPostgres()),
                    com.example.smartfooddeliverysystem.presentation.UserSession.getCurrentUser(),
                    com.example.smartfooddeliverysystem.presentation.DeliveryServices.createWorkflow());
            contentPane.setCenter(view);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load orders", e);
        }
    }
}