package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.ViewSupport;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.service.MenuService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import java.io.IOException;
import java.math.RoundingMode;

public class MenuItemCardManagerController {
    public interface Listener {
        void onEditRequested(MenuItem item);
        void onItemRemoved(MenuItem item);
        void onAvailabilityChanged(MenuItem item);
        void onBusyChanged(boolean busy);
        void onFailure(String message);
    }
    @FXML private ToggleButton availableToggle;
    @FXML private Button editBtn, removeBtn;
    @FXML private Label itemDesc, itemName, itemPrice;
    @FXML private ImageView itemImage;
    @FXML private VBox imagePlaceholder;
    private MenuItem item;
    private MenuService menuService;
    private Listener listener;
    private User manager;
    private boolean busy, confirming;

    public void init(MenuItem item, MenuService service, Listener listener) {
        this.item = item;
        this.menuService = service;
        this.listener = listener;
        manager = UserSession.getInstance().getCurrentUser();
        itemName.setText(item.getName());
        itemName.setTooltip(new Tooltip(item.getName()));
        itemDesc.setText(item.getDescription() == null ? "" : item.getDescription());
        itemDesc.setTooltip(new Tooltip(itemDesc.getText()));
        itemPrice.setText("$" + item.getPrice().setScale(2, RoundingMode.HALF_UP).toPlainString());
        ViewSupport.availability(availableToggle, item.isAvailable());
        ViewSupport.image(itemImage, imagePlaceholder, item.getImageUrl());
    }

    private boolean currentSession() {
        try { return UserSession.getInstance().getCurrentUser() == manager; }
        catch (IllegalStateException error) { return false; }
    }

    @FXML private void availableToggleAction() {
        if (busy || !currentSession()) return;
        boolean next = !item.isAvailable();
        ViewSupport.availability(availableToggle, item.isAvailable());
        setBusy(true);
        UiTasks.run(() -> { menuService.setItemAvailability(manager, item.getId(), next); return next; }, value -> {
            if (!currentSession()) return;
            item = new MenuItem(item.getId(), item.getRestaurantId(), item.getName(), item.getDescription(), item.getPrice(),
                    item.getImageUrl(), value, item.isActive(), item.getCreatedAt());
            ViewSupport.availability(availableToggle, value);
            setBusy(false);
            listener.onAvailabilityChanged(item);
        }, error -> {
            if (!currentSession()) return;
            ViewSupport.availability(availableToggle, item.isAvailable());
            setBusy(false);
            listener.onFailure("Could not update item availability. Please refresh before trying again.");
        });
    }

    @FXML private void editAction() {
        if (!busy && currentSession()) listener.onEditRequested(item);
    }

    @FXML private void removeAction() {
        if (busy || confirming || !currentSession()) return;
        confirming = true;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/MenuConfirmationDialog.fxml"));
            Parent content = loader.load();
            ((Label)loader.getNamespace().get("subjectLabel")).setText(item.getName());
            loader.<ConfirmationDialogController>getController().initializeData("Remove this menu item?",
                    "The item will be removed from your menu. Existing order history is kept.", "Remove item", this::remove);
            ModalDialogs.create(removeBtn, content, "Remove menu item", () -> false).showAndWait();
        } catch (IOException error) {
            listener.onFailure("Could not open the removal confirmation.");
        } finally { confirming = false; }
    }

    private void remove() {
        if (busy || !currentSession()) return;
        setBusy(true);
        UiTasks.run(() -> { menuService.deleteMenuItem(manager, item.getId()); return true; }, saved -> {
            if (!currentSession()) return;
            setBusy(false);
            listener.onItemRemoved(item);
        }, error -> {
            if (!currentSession()) return;
            setBusy(false);
            listener.onFailure("Could not confirm removal. Refresh the menu before trying again.");
        });
    }

    private void setBusy(boolean value) {
        busy = value;
        availableToggle.setDisable(value);
        editBtn.setDisable(value);
        removeBtn.setDisable(value);
        listener.onBusyChanged(value);
    }
}
