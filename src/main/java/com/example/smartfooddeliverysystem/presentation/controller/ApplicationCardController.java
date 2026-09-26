package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.Consumer;

public class ApplicationCardController {

    @FXML
    private Label restName;

    @FXML
    private Label appliedTime;

    private Restaurant restaurant;
    private Consumer<Restaurant> onCardClicked;

    public void setRestaurant(Restaurant restaurant) {
        this.restaurant = restaurant;
        restName.setText(restaurant.getName());
        appliedTime.setText(formatAppliedTime(restaurant.getCreatedAt()));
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

    private String formatAppliedTime(LocalDateTime createdAt) {
        Duration duration = Duration.between(createdAt, LocalDateTime.now());
        long hours = duration.toHours();
        if (hours < 1) {
            return "Applied just now";
        } else if (hours < 24) {
            return "Applied " + hours + "h ago";
        } else {
            return "Applied " + (hours / 24) + "d ago";
        }
    }
}