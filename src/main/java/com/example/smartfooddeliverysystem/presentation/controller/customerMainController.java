package com.example.smartfooddeliverysystem.presentation.controller;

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

            mainBorderPane.setCenter(restaurantsView);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
