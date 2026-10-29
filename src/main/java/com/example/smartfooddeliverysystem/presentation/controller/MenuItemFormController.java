package com.example.smartfooddeliverysystem.presentation.controller;
import java.io.UncheckedIOException;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.ViewSupport;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.service.MenuService;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import java.io.File;
import java.io.FileInputStream;
import java.math.BigDecimal;

public class MenuItemFormController {
    @FXML private ToggleButton availableToggle;
    @FXML private Button cancelBtn, closeBtn, saveBtn, uploadImageBtn;
    @FXML private TextArea itemDesc;
    @FXML private TextField itemName, itemPrice;
    @FXML private Label formTitle, validationLabel, photoFilename, availabilityMessage;
    @FXML private ImageView photoPreview;
    @FXML private VBox photoPlaceholder;
    private MenuService menuService;
    private Long restaurantId;
    private MenuItem original;
    private Runnable onSaved;
    private File selectedImage;
    private User manager;
    private boolean saving, imageLoading, closed;
    private long imageRevision;

    @FXML public void initialize() {
        itemName.textProperty().addListener((o,a,b) -> controls());
        itemPrice.textProperty().addListener((o,a,b) -> controls());
        availableToggle.setSelected(true);
        updateAvailability();
        controls();
    }

    public void init(MenuService service, Long restaurantId, MenuItem item, Runnable onSaved) {
        this.menuService = service;
        this.restaurantId = restaurantId;
        this.original = item;
        this.onSaved = onSaved;
        manager = UserSession.getInstance().getCurrentUser();
        formTitle.setText(item == null ? "Add menu item" : "Edit menu item");
        saveBtn.setText(item == null ? "Add item" : "Save changes");
        if (item != null) {
            itemName.setText(item.getName());
            itemDesc.setText(item.getDescription() == null ? "" : item.getDescription());
            itemPrice.setText(item.getPrice().toPlainString());
            availableToggle.setSelected(item.isAvailable());
            ViewSupport.image(photoPreview, photoPlaceholder, item.getImageUrl());
            if (item.getImageUrl() != null && !item.getImageUrl().isBlank()) {
                uploadImageBtn.setText("Change photo");
                photoFilename.setText("Current photo is kept unless replaced.");
            }
        }
        updateAvailability();
        controls();
    }

    public boolean isSaving() { return saving; }

    public void dispose() { closed = true; imageRevision++; }

    private boolean currentSession() {
        try { return !closed && UserSession.getInstance().getCurrentUser() == manager; }
        catch (IllegalStateException error) { return false; }
    }

    @FXML private void availableToggleAction() { updateAvailability(); }

    private void updateAvailability() {
        ViewSupport.availability(availableToggle, availableToggle.isSelected());
        availabilityMessage.setText(availableToggle.isSelected()
                ? "Customers can order this item when the restaurant is open."
                : "This item is shown as unavailable to customers.");
    }

    protected File chooseImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose menu item photo");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Photos", "*.png", "*.jpg", "*.jpeg"));
        return chooser.showOpenDialog(uploadImageBtn.getScene().getWindow());
    }

    @FXML private void uploadImageAction() {
        if (saving || imageLoading || !currentSession()) return;
        File candidate = chooseImage();
        if (candidate == null) return;
        long revision = ++imageRevision;
        imageLoading = true;
        controls();
        feedback("Loading image preview…", false);
        UiTasks.run(() -> {
            try (FileInputStream input = new FileInputStream(candidate)) {
                Image image = new Image(input, 360, 324, true, true);
                if (image.isError() || image.getWidth() <= 0) throw new IllegalArgumentException("Invalid image");
                return image;
            }
        }, image -> {
            if (!currentSession() || revision != imageRevision) return;
            imageLoading = false;
            selectedImage = candidate;
            photoPreview.setImage(image);
            photoPlaceholder.setVisible(false);
            photoFilename.setText(candidate.getName());
            photoFilename.setTooltip(new Tooltip(candidate.getName()));
            uploadImageBtn.setText("Change photo");
            feedback("", false);
            controls();
        }, error -> {
            if (!currentSession() || revision != imageRevision) return;
            imageLoading = false;
            feedback("This image could not be opened. Choose a valid PNG or JPG file.", true);
            controls();
        });
    }

    @FXML private void saveAction() {
        if (saving || imageLoading || !currentSession()) return;
        String name = itemName.getText().trim();
        BigDecimal price;
        try {
            if (name.isEmpty()) throw new IllegalArgumentException("Enter an item name.");
            price = new BigDecimal(itemPrice.getText().trim());
            if (price.signum() <= 0 || price.scale() > 2 || price.compareTo(new BigDecimal("99999999.99")) > 0)
                throw new IllegalArgumentException("Enter a positive price with up to 2 decimal places.");
        } catch (IllegalArgumentException error) {
            feedback(error instanceof NumberFormatException ? "Enter a valid price, for example 12.50." : error.getMessage(), true);
            return;
        }
        String description = itemDesc.getText().isBlank() ? null : itemDesc.getText().trim();
        boolean available = availableToggle.isSelected();
        File image = selectedImage;
        saving = true;
        controls();
        feedback("Saving menu item…", false);
        UiTasks.run(() -> {
            if (original == null) menuService.addMenuItem(manager, restaurantId, name, description, price, image, available);
            else menuService.updateMenuItem(manager, original.getId(), name, description, price, image, available);
            return true;
        }, saved -> {
            saving = false;
            if (!currentSession()) {
                dispose();
                ModalDialogs.close(saveBtn);
                return;
            }
            dispose();
            ModalDialogs.close(saveBtn);
            onSaved.run();
        }, error -> {
            saving = false;
            if (!currentSession()) {
                dispose();
                ModalDialogs.close(saveBtn);
                return;
            }
            feedback(error instanceof IllegalArgumentException || error instanceof UncheckedIOException ? error.getMessage()
                    : "Could not save the menu item. Your entries and selected photo have been kept. Please try again.", true);
            controls();
        });
    }

    @FXML private void cancelAction() {
        if (saving) return;
        dispose();
        ModalDialogs.close(saveBtn);
    }

    private void feedback(String text, boolean error) {
        validationLabel.setText(text);
        validationLabel.setVisible(!text.isBlank());
        validationLabel.setManaged(!text.isBlank());
        validationLabel.setStyle(error ? "-fx-text-fill:#A9534D;" : "-fx-text-fill:#627F91;");
    }

    private void controls() {
        saveBtn.setDisable(saving || imageLoading || itemName.getText().isBlank() || itemPrice.getText().isBlank());
        uploadImageBtn.setDisable(saving || imageLoading);
        itemName.setDisable(saving);
        itemDesc.setDisable(saving);
        itemPrice.setDisable(saving);
        availableToggle.setDisable(saving);
        cancelBtn.setDisable(saving);
        closeBtn.setDisable(saving);
    }
}
