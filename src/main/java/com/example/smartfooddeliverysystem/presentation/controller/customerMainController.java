package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;

import java.io.IOException;

public class customerMainController {
    private final com.example.smartfooddeliverysystem.service.OrderService orderService =
            new com.example.smartfooddeliverysystem.service.OrderService(
                    new com.example.smartfooddeliverysystem.repository.OrderRepositoryPostgres(),
                    new com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres(),
                    new com.example.smartfooddeliverysystem.repository.MenuItemRepositoryPostgres());

    @FXML
    private BorderPane mainBorderPane;

    @FXML
    private Button HomeScreenCustomer;

    @FXML
    private Button MyOrdersBtn;

    @FXML
    public void initialize() {
        loadRestaurantsView();
    }

    @FXML
    void handleHomeScreenAction(ActionEvent event) {
        loadRestaurantsView();
    }


    private void loadRestaurantsView() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/Restaurants.fxml"));
            Parent restaurantsView = loader.load();
            RestuarentsController controller = loader.getController();
            controller.setOnRestaurantSelected(this::loadMenuView);
            mainBorderPane.setCenter(restaurantsView);
        } catch (IOException e) {
            e.printStackTrace();
        }

    }
    private void loadMenuView(Restaurant selectedRestaurant) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/CustomerMenuOrder.fxml"));
            Parent orderView = loader.load();

            CustomerMenuOrderController controller = loader.getController();
            controller.setOrderService(orderService);
            controller.setOnCheckout(this::loadCheckoutView);
            controller.initializeData(selectedRestaurant);


            mainBorderPane.setCenter(orderView);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    private void loadCheckoutView(Restaurant restaurant) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/CustomerCheckout.fxml"));
            Parent checkoutView = loader.load();
            CustomerCheckoutController controller = loader.getController();
            controller.initializeData(restaurant, orderService, () -> loadMenuView(restaurant), this::loadRestaurantsView);
            mainBorderPane.setCenter(checkoutView);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load checkout", e);
        }
    }


    public void showMyOrders(ActionEvent actionEvent) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/CustomerOrders.fxml"));
            Parent customerOrdersView = loader.load();

            // If CustomerOrdersController needs the orderService, pass it here:
            CustomerOrdersController controller = loader.getController();
            if (controller != null) {
                // controller.setOrderService(orderService); // Uncomment if your controller requires the service
            }

            mainBorderPane.setCenter(customerOrdersView);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
