package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.presentation.util.AlertHelper;
import com.example.smartfooddeliverysystem.presentation.util.ToggleStyles;
import com.example.smartfooddeliverysystem.service.MenuService;

import javafx.beans.binding.Bindings;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.math.BigDecimal;

public class MenuItemFormController {

    // menu_items.price is NUMERIC(10,2)
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    @FXML
    private ToggleButton availableToggle;

    @FXML
    private Button cancelBtn;

    @FXML
    private TextField itemDesc;

    @FXML
    private TextField itemName;

    @FXML
    private TextField itemPrice;

    @FXML
    private Button saveBtn;

    @FXML
    private Button uploadImageBtn;

    // Optional: give the title label in MenuItemForm.fxml fx:id="formTitle" to get add/edit titles
    @FXML
    private Label formTitle;

    private MenuService menuService;
    private Long restaurantId;
    private MenuItem itemBeingEdited; // null means "add new item"
    private Runnable onSaved;
    private File selectedImage;

    @FXML
    public void initialize() {
        saveBtn.disableProperty().bind(
                Bindings.isEmpty(itemName.textProperty())
                        .or(Bindings.isEmpty(itemPrice.textProperty()))
        );

        availableToggle.setSelected(true);
        ToggleStyles.applyAvailability(availableToggle);
    }

    public void init(MenuService menuService, Long restaurantId, MenuItem itemToEdit, Runnable onSaved) {
        this.menuService = menuService;
        this.restaurantId = restaurantId;
        this.itemBeingEdited = itemToEdit;
        this.onSaved = onSaved;

        if (itemToEdit == null) {
            setTitle("Add new menu item");
            return;
        }

        setTitle("Edit menu item");
        itemName.setText(itemToEdit.getName());
        itemDesc.setText(itemToEdit.getDescription() == null ? "" : itemToEdit.getDescription());
        itemPrice.setText(itemToEdit.getPrice().toPlainString());
        availableToggle.setSelected(itemToEdit.isAvailable());
        ToggleStyles.applyAvailability(availableToggle);
        uploadImageBtn.setText("Change image");
    }

    @FXML
    void availableToggleAction(ActionEvent event) {
        ToggleStyles.applyAvailability(availableToggle);
    }

    @FXML
    void cancelAction(ActionEvent event) {
        closeWindow();
    }

    @FXML
    void uploadImageAction(ActionEvent event) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Dish Image");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg")
        );

        File file = fileChooser.showOpenDialog((Stage) uploadImageBtn.getScene().getWindow());
        if (file != null) {
            selectedImage = file;
            uploadImageBtn.setText(file.getName());
        }
    }

    @FXML
    void saveAction(ActionEvent event) {
        String name = itemName.getText().trim();
        if (name.isEmpty()) {
            AlertHelper.showError("Invalid item", "Item name cannot be empty.");
            return;
        }

        BigDecimal price = parsePrice(itemPrice.getText());
        if (price == null) {
            return; // parsePrice already told the user what's wrong
        }

        String description = itemDesc.getText().isBlank() ? null : itemDesc.getText().trim();
        boolean available = availableToggle.isSelected();

        try {
            if (itemBeingEdited == null) {
                MenuItem created = menuService.addMenuItem(restaurantId, name, description, price, selectedImage);
                if (!available) {
                    menuService.setItemAvailability(created.getId(), false);
                }
            } else {
                menuService.updateMenuItem(itemBeingEdited.getId(), name, description, price, selectedImage);
                if (available != itemBeingEdited.isAvailable()) {
                    menuService.setItemAvailability(itemBeingEdited.getId(), available);
                }
            }
        } catch (RuntimeException e) {
            AlertHelper.showError("Save failed", "Could not save the menu item: " + e.getMessage());
            return;
        }

        onSaved.run();
        closeWindow();
    }

    private BigDecimal parsePrice(String text) {
        try {
            BigDecimal price = new BigDecimal(text.trim());
            if (price.signum() <= 0) {
                AlertHelper.showError("Invalid price", "Price must be greater than zero.");
                return null;
            }
            if (price.scale() > 2) {
                AlertHelper.showError("Invalid price", "Price can have at most 2 decimal places.");
                return null;
            }
            if (price.compareTo(MAX_PRICE) > 0) {
                AlertHelper.showError("Invalid price", "Price is too large.");
                return null;
            }
            return price;
        } catch (NumberFormatException e) {
            AlertHelper.showError("Invalid price", "Please enter a valid number, for example 12.50.");
            return null;
        }
    }

    private void setTitle(String text) {
        if (formTitle != null) {
            formTitle.setText(text);
        }
    }

    private void closeWindow() {
        ((Stage) saveBtn.getScene().getWindow()).close();
    }
}