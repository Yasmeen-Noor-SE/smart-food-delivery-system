package com.example.smartfooddeliverysystem.presentation.util;

import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

public final class MenuDisplay {
    private MenuDisplay() { }

    public static void availability(ToggleButton button, boolean available) {
        state(button, available, false);
    }

    public static void restaurant(ToggleButton button, boolean open) {
        state(button, open, true);
    }

    private static void state(ToggleButton button, boolean on, boolean restaurant) {
        button.getStyleClass().removeAll("item-available", "item-unavailable", "restaurant-open", "restaurant-closed");
        button.getStyleClass().add(restaurant ? on ? "restaurant-open" : "restaurant-closed"
                : on ? "item-available" : "item-unavailable");
        button.setSelected(on);
        button.setText(restaurant ? on ? "Open for orders" : "Closed for orders" : on ? "Available" : "Unavailable");
        button.setAccessibleText(restaurant ? on ? "Restaurant open for orders. Click to close." : "Restaurant closed for orders. Click to open."
                : on ? "Item available. Click to mark unavailable." : "Item unavailable. Click to make available.");
    }

    public static void image(ImageView view, Node placeholder, String url) {
        view.setImage(null);
        placeholder.setVisible(true);
        if (url == null || url.isBlank()) return;
        try {
            Image image = new Image(url, 360, 324, true, true, true);
            view.setImage(image);
            Runnable update = () -> {
                if (view.getImage() == image) placeholder.setVisible(image.isError() || image.getProgress() < 1);
            };
            image.progressProperty().addListener(o -> update.run());
            image.errorProperty().addListener(o -> update.run());
            update.run();
        } catch (IllegalArgumentException error) {
            view.setImage(null);
        }
    }
}
