package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.service.CartService;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.util.function.BiConsumer;

public class DishCardController {
    @FXML private Label DishName;
    @FXML private Label DishPrice;
    @FXML private ImageView dishImage;
    @FXML private Button addButton;
    @FXML private Button removeButton;
    @FXML private Label dishDescription;

    private MenuItem menuItem;

    private int currentQuantity = 0;
    private BiConsumer<MenuItem, Integer> quantityChangeListener;

    @FXML
    public void initialize() {
        addButton.setOnAction(event -> handleAdd());
        removeButton.setOnAction(event -> handleSubtract());
    }
    
    public void setData(MenuItem menuItem)
    {
        this.menuItem = menuItem;
        DishName.setText(menuItem.getName() != null ? menuItem.getName() : "Item");
        DishPrice.setText(menuItem.getPrice() != null ? "$" + menuItem.getPrice().toString() : "$0.00");

        if (dishDescription != null) {
            dishDescription.setText(menuItem.getDescription() != null ? menuItem.getDescription() : "");
        }

        if (menuItem.getImageUrl() != null && !menuItem.getImageUrl().isBlank()) {
            try {
                dishImage.setImage(new Image(menuItem.getImageUrl(), true));
            } catch (Exception e) {
                dishImage.setImage(null);
            }
        }
    }

    // Overloaded method to handle quantity updates
    public void setData(MenuItem menuItem, BiConsumer<MenuItem, Integer> listener) {
        this.menuItem = menuItem;
        this.quantityChangeListener = listener;

        DishName.setText(menuItem.getName() != null ? menuItem.getName() : "Item");
        DishPrice.setText(menuItem.getPrice() != null ? "$" + menuItem.getPrice().toString() : "$0.00");

        if (dishDescription != null) {
            dishDescription.setText(menuItem.getDescription() != null ? menuItem.getDescription() : "");
        }


        if (menuItem.getImageUrl() != null && !menuItem.getImageUrl().isBlank()) {
            try {
                dishImage.setImage(new Image(menuItem.getImageUrl(), true));
            } catch (Exception e) {
                dishImage.setImage(null);
            }
        }
    }
    private void handleAdd() {
        if (menuItem == null) return;
        syncQuantityFromCart();
        currentQuantity++;

        // 1. Update CartService directly
        CartService.getInstance().updateQuantity(menuItem.getId(), currentQuantity);
        if (currentQuantity == 1) {
            CartService.getInstance().addItem(menuItem, 1);
        }

        // 2. Notify order controller listener to refresh sidebar UI
        notifyListener();
    }

    private void handleSubtract() {
        if (menuItem == null) return;
        syncQuantityFromCart();
        if (currentQuantity <= 0) return;
        currentQuantity--;

        // 1. Update CartService directly
        CartService.getInstance().updateQuantity(menuItem.getId(), currentQuantity);

        // 2. Notify order controller listener to refresh sidebar UI
        notifyListener();
    }

    private void notifyListener() {
        if (quantityChangeListener != null && menuItem != null) {
            quantityChangeListener.accept(menuItem, currentQuantity);
        }
    }

    private void syncQuantityFromCart() {
        currentQuantity = CartService.getInstance().getItems().stream()
                .filter(item -> item.getMenuItem().getId().equals(menuItem.getId()))
                .mapToInt(item -> item.getQuantity()).findFirst().orElse(0);
    }

    public void resetQuantity() {
        this.currentQuantity = 0;
    }
}
