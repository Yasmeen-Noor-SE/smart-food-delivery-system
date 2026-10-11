package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;

import com.example.smartfooddeliverysystem.presentation.util.TimeDisplay;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import java.util.function.Consumer;

public class ApplicationCardController {

    @FXML
    private Label restName;

    @FXML
    private Label appliedTime;

    private Restaurant restaurant;
    private Consumer<Restaurant> onCardClicked;
    private TimeDisplay timeDisplay = new TimeDisplay(ApplicationTime.system());
    public void setTime(ApplicationTime time) { timeDisplay = new TimeDisplay(time); }

    public void setRestaurant(Restaurant restaurant) {
        this.restaurant = restaurant;
        restName.setText(restaurant.getName());
        appliedTime.setText(timeDisplay.applicationAge(restaurant.getCreatedAt()));
    }

    public void setOnCardClicked(Consumer<Restaurant> callback) {
        this.onCardClicked = callback;
    }

    @FXML
    void onCardClicked(MouseEvent event) {
        if (onCardClicked != null && restaurant != null) {
            onCardClicked.accept(restaurant);
        }
    }

}
