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
    @FXML
    private BorderPane mainBorderPane;

    @FXML
    private Button HomeScreenCustomer;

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
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/Menu.fxml"));
            Parent menuView = loader.load();

            MenuController menuController = loader.getController();
            menuController.loadMenuForRestaurant(selectedRestaurant);
            menuController.setOnBackCallback(this::loadRestaurantsView);

            mainBorderPane.setCenter(menuView);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
