package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.presentation.util.AlertHelper;
import com.example.smartfooddeliverysystem.presentation.util.ToggleStyles;
import com.example.smartfooddeliverysystem.service.MenuService;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

public class MenuItemCardManagerController {

    // How a card reports back to the list that owns it
    public interface Listener {
        void onEditRequested(MenuItem item);

        void onItemRemoved();
    }

    @FXML
    private ToggleButton availableToggle;

    @FXML
    private Button editBtn;

    @FXML
    private Label itemDesc;

    @FXML
    private ImageView itemImage;

    @FXML
    private Label itemName;

    @FXML
    private Label itemPrice;

    @FXML
    private Button removeBtn;

    private MenuItem item;
    private MenuService menuService;
    private Listener listener;

    public void init(MenuItem item, MenuService menuService, Listener listener) {
        this.item = item;
        this.menuService = menuService;
        this.listener = listener;

        itemName.setText(item.getName());
        itemDesc.setText(item.getDescription() == null ? "" : item.getDescription());
        itemPrice.setText(String.format("$%.2f", item.getPrice()));

        availableToggle.setSelected(item.isAvailable());
        ToggleStyles.applyAvailability(availableToggle);

        if (item.getImageUrl() != null && !item.getImageUrl().isBlank()) {
            // last argument = load in the background so the list doesn't freeze
            itemImage.setImage(new Image(item.getImageUrl(), 305, 150, true, true, true));
        }
    }

    @FXML
    void availableToggleAction(ActionEvent event) {
        boolean available = availableToggle.isSelected();
        try {
            menuService.setItemAvailability(item.getId(), available);
        } catch (RuntimeException e) {
            availableToggle.setSelected(!available); // revert the visual state
            AlertHelper.showError("Could not update availability", e.getMessage());
        }
        ToggleStyles.applyAvailability(availableToggle);
    }

    @FXML
    void editAction(ActionEvent event) {
        listener.onEditRequested(item);
    }

    @FXML
    void removeAction(ActionEvent event) {
        boolean confirmed = AlertHelper.confirm("Remove item",
                "Remove \"" + item.getName() + "\" from your menu?");
        if (!confirmed) {
            return;
        }
        try {
            menuService.deleteMenuItem(item.getId()); // soft delete
            listener.onItemRemoved();
        } catch (RuntimeException e) {
            AlertHelper.showError("Could not remove item", e.getMessage());
        }
    }
}