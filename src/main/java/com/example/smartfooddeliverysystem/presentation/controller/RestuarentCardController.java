package com.example.smartfooddeliverysystem.presentation.controller;


import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

public class RestuarentCardController {
    @FXML private VBox cardContainer;
    @FXML private ImageView PhotoOfTheRestaurant;
    @FXML private Label nameLabel;
    @FXML private Label CuisineLabel;
    @FXML private Label StatusLabel;

    private Restaurant restaurant;
    private Consumer<Restaurant> onCardClicked;

    public void setData(Restaurant restaurant){
        this.restaurant = restaurant;
        nameLabel.setText(restaurant.getName() != null ? restaurant.getName() : "Unknown Restaurant");

        if (restaurant.isOpen()) {
            StatusLabel.setText("Open");
            StatusLabel.setStyle("-fx-background-color: #2e7d32; -fx-text-fill: white;");
        } else {
            StatusLabel.setText("Closed");
            StatusLabel.setStyle("-fx-background-color: #c62828; -fx-text-fill: white;");
        }

        if (restaurant.getIconUrl() != null && !restaurant.getIconUrl().isBlank()) {
            try {
                Image image = new Image(restaurant.getIconUrl(), true);
                PhotoOfTheRestaurant.setImage(image);
            } catch (Exception e) {
                PhotoOfTheRestaurant.setImage(null);
            }
        }

    }

    public void setOnCardClicked(Consumer<Restaurant> callback) {
        this.onCardClicked = callback;
    }

    @FXML
    private void initialize() {
        if (cardContainer != null) {
            cardContainer.setOnMouseClicked(this::onCardClicked);
        }
    }

    @FXML
    private void onCardClicked(MouseEvent event) {
        if (onCardClicked != null && restaurant != null) {
            onCardClicked.accept(restaurant);
        }
    }

}
