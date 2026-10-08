package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.AlertHelper;
import com.example.smartfooddeliverysystem.presentation.util.ToggleStyles;
import com.example.smartfooddeliverysystem.repository.MenuItemRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.UserRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.storage.SupabaseFileStorageService;
import com.example.smartfooddeliverysystem.service.MenuService;
import com.example.smartfooddeliverysystem.service.RestaurantOnboardingService;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MenuItemsController {

    private record CardEntry(MenuItem item, Node node) {
    }

    @FXML
    private VBox itemsContainer;

    @FXML
    private Button newItemBtn;

    @FXML
    private ToggleButton openCloseToggle;

    @FXML
    private Label restName;

    @FXML
    private TextField searchBar;

    private final RestaurantOnboardingService onboardingService =
            new RestaurantOnboardingService(new RestaurantRepositoryPostgres(), new UserRepositoryPostgres());

    private final MenuService menuService =
            new MenuService(new MenuItemRepositoryPostgres(), new SupabaseFileStorageService());

    private final List<CardEntry> cards = new ArrayList<>();
    private final Label emptyLabel = new Label();

    private Restaurant restaurant;

    private final MenuItemCardManagerController.Listener cardListener =
            new MenuItemCardManagerController.Listener() {
                @Override
                public void onEditRequested(MenuItem item) {
                    openForm(item);
                }

                @Override
                public void onItemRemoved() {
                    loadItems();
                }
            };

    @FXML
    public void initialize() {
        User user = UserSession.getCurrentUser();
        restaurant = onboardingService.getRestaurantForManager(user.getId())
                .orElseThrow(() -> new IllegalStateException("No restaurant is linked to this manager account"));

        restName.setText(restaurant.getName());
        openCloseToggle.setSelected(restaurant.isOpen());
        ToggleStyles.applyOpenClosed(openCloseToggle);

        emptyLabel.setStyle("-fx-font-size: 15; -fx-text-fill: #3368A0; -fx-padding: 20;");

        // Live search: filters the already-built cards, no reloading per keystroke
        searchBar.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        loadItems();
    }

    @FXML
    void newItemAction(ActionEvent event) {
        openForm(null);
    }

    @FXML
    void openCloseToggleAction(ActionEvent event) {
        boolean open = openCloseToggle.isSelected();
        try {
            onboardingService.setRestaurantOpen(restaurant.getId(), open);
        } catch (RuntimeException e) {
            openCloseToggle.setSelected(!open); // revert the visual state
            AlertHelper.showError("Could not update status", e.getMessage());
        }
        ToggleStyles.applyOpenClosed(openCloseToggle);
    }

    private void loadItems() {
        itemsContainer.getChildren().setAll(emptyLabel);
        cards.clear();

        for (MenuItem item : menuService.getMenuForRestaurant(restaurant.getId())) {
            Node card = buildCard(item);
            cards.add(new CardEntry(item, card));
            itemsContainer.getChildren().add(card);
        }
        applyFilter(searchBar.getText());
    }

    private Node buildCard(MenuItem item) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/MenuItemCardManager.fxml"));
            Parent card = loader.load();
            MenuItemCardManagerController controller = loader.getController();
            controller.init(item, menuService, cardListener);
            return card;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load menu item card", e);
        }
    }

    private void applyFilter(String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        int visibleCount = 0;

        for (CardEntry entry : cards) {
            boolean matches = matches(entry.item(), query);
            entry.node().setVisible(matches);
            entry.node().setManaged(matches);
            if (matches) {
                visibleCount++;
            }
        }

        boolean showEmpty = visibleCount == 0;
        emptyLabel.setText(cards.isEmpty()
                ? "No menu items yet. Click \"Add new item\" to create your first one."
                : "No items match your search.");
        emptyLabel.setVisible(showEmpty);
        emptyLabel.setManaged(showEmpty);
    }

    private boolean matches(MenuItem item, String query) {
        if (query.isEmpty()) {
            return true;
        }
        String description = item.getDescription() == null ? "" : item.getDescription().toLowerCase(Locale.ROOT);
        return item.getName().toLowerCase(Locale.ROOT).contains(query) || description.contains(query);
    }

    // itemToEdit == null means "add new item"
    private void openForm(MenuItem itemToEdit) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/MenuItemForm.fxml"));
            Parent root = loader.load();

            MenuItemFormController form = loader.getController();
            form.init(menuService, restaurant.getId(), itemToEdit, this::loadItems);

            Stage dialog = new Stage();
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.initOwner(newItemBtn.getScene().getWindow());
            dialog.setTitle(itemToEdit == null ? "Add menu item" : "Edit menu item");
            dialog.setScene(new Scene(root));
            dialog.setResizable(false);
            dialog.showAndWait();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load the menu item form", e);
        }
    }
}