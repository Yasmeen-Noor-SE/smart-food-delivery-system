package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.presentation.util.TimeDisplay;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import java.util.function.Consumer;

public class ApplicationCardController {
    @FXML private Button applicationCard;
    @FXML private Label restName, appliedTime, cardLocation;
    private Restaurant restaurant;
    private Consumer<Restaurant> onCardClicked;
    private TimeDisplay timeDisplay = new TimeDisplay(ApplicationTime.system());
    public void setTime(ApplicationTime time) { timeDisplay = new TimeDisplay(time); }
    public void setRestaurant(Restaurant restaurant) {
        this.restaurant = restaurant;
        restName.setText(restaurant.getName());
        appliedTime.setText(timeDisplay.applicationAge(restaurant.getCreatedAt()));
        cardLocation.setText(location(restaurant));
    }
    static String location(Restaurant restaurant) {
        String city = restaurant.getCity() == null ? "" : restaurant.getCity().trim();
        String street = restaurant.getStreet() == null ? "" : restaurant.getStreet().trim();
        return city.isEmpty() ? street.isEmpty() ? "Location not provided" : street : street.isEmpty() ? city : city + ", " + street;
    }
    public void setSelected(boolean selected) {
        applicationCard.getStyleClass().remove("selected");
        if (selected) applicationCard.getStyleClass().add("selected");
    }
    public void setOnCardClicked(Consumer<Restaurant> callback) { onCardClicked = callback; }
    @FXML private void onCardClicked() {
        if (onCardClicked != null && restaurant != null) onCardClicked.accept(restaurant);
    }
}
