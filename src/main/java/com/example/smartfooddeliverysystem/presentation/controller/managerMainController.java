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
    @FXML private Button managerPricingNav;
    @FXML private void logoutAction() {
        try {
            com.example.smartfooddeliverysystem.presentation.SceneManager.logout();
        } catch (IOException error) {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.ERROR,
                    "Unable to open the login screen. Please try logging out again.");
            alert.setHeaderText("Log out failed");
            alert.initOwner(contentPane.getScene().getWindow());
            alert.showAndWait();
        }
    }

    private void select(Button active) {
        for(Button b:new Button[]{restaurantMenu,OrdersPage,managerPricingNav}) {
            b.getStyleClass().remove("sidebar-btn-active");if(b==active)b.getStyleClass().add("sidebar-btn-active");
        }
    }
    @FXML private void promotionsAction() {
        try {
            FXMLLoader loader=new FXMLLoader(getClass().getResource("/views/ManagerPromotionsPage.fxml"));
            javafx.scene.Parent page=loader.load();
            loader.<ManagerPromotionsPageController>getController().initializeData(
                com.example.smartfooddeliverysystem.presentation.PricingServices.promotions(),com.example.smartfooddeliverysystem.presentation.UserSession.getCurrentUser());
            contentPane.setCenter(page);select(managerPricingNav);
        }catch(IOException e){throw new UncheckedIOException("Unable to open promotions",e);}
    }

    @FXML
    public void initialize() {
        loadMenuItems();  
    }

    @FXML
    void restaurantAction(ActionEvent event) {
        loadMenuItems();
    }

    private void loadMenuItems() {
        select(restaurantMenu);
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/MenuItems.fxml"));
            contentPane.setCenter(loader.load());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load the menu view", e);
        }
    }

    @FXML
    void OrdersPageAction(ActionEvent event) {
        select(OrdersPage);
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/ManagerOrdersPage.fxml"));
            javafx.scene.Parent view = loader.load();
            ManagerOrdersPageController controller = loader.getController();
            controller.setPaymentService(com.example.smartfooddeliverysystem.presentation.PaymentServices.create());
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
