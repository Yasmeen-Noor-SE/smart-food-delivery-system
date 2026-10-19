package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.presentation.UserSession;
import com.example.smartfooddeliverysystem.presentation.util.MenuDisplay;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import com.example.smartfooddeliverysystem.presentation.util.UiTasks;
import com.example.smartfooddeliverysystem.repository.MenuItemRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.UserRepositoryPostgres;
import com.example.smartfooddeliverysystem.repository.storage.SupabaseFileStorageService;
import com.example.smartfooddeliverysystem.service.MenuService;
import com.example.smartfooddeliverysystem.service.RestaurantOnboardingService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.io.IOException;
import java.util.*;

public class MenuItemsController {
    private record CardEntry(MenuItem item, Node node) { }
    private record Snapshot(Restaurant restaurant, List<MenuItem> items) { }
    @FXML private VBox itemsContainer;
    @FXML private Button newItemBtn, refreshMenuButton;
    @FXML private ToggleButton openCloseToggle, allFilter, availableFilter, unavailableFilter;
    @FXML private Label restName, restaurantStatusHint, resultsLabel, statusLabel;
    @FXML private TextField searchBar;
    private RestaurantOnboardingService onboardingService =
            new RestaurantOnboardingService(new RestaurantRepositoryPostgres(), new UserRepositoryPostgres());
    private MenuService menuService = new MenuService(new MenuItemRepositoryPostgres(), new SupabaseFileStorageService());
    private final List<CardEntry> cards = new ArrayList<>();
    private User manager;
    private Restaurant restaurant;
    private boolean loading, mutating, loaded, formOpen, restaurantOpen;
    private long revision;
    private final ToggleGroup filters = new ToggleGroup();

    public void setServices(RestaurantOnboardingService onboarding, MenuService menu) {
        onboardingService = Objects.requireNonNull(onboarding);
        menuService = Objects.requireNonNull(menu);
    }

    @FXML public void initialize() {
        manager = UserSession.getCurrentUser();
        for (ToggleButton button : new ToggleButton[]{allFilter, availableFilter, unavailableFilter}) button.setToggleGroup(filters);
        allFilter.setSelected(true);
        filters.selectedToggleProperty().addListener((o, previous, selected) -> {
            if (selected == null) {
                if (previous != null) previous.setSelected(true);
            } else applyFilter();
        });
        searchBar.textProperty().addListener((o, a, b) -> applyFilter());
        loadMenu();
    }

    private boolean currentSession() {
        try { return UserSession.getCurrentUser() == manager; }
        catch (IllegalStateException error) { return false; }
    }

    @FXML private void refreshAction() { if (!loading && !mutating && !formOpen) loadMenu(); }

    private void loadMenu() {
        if (!currentSession() || loading || mutating) return;
        loading = true;
        long request = ++revision;
        controls();
        statusLabel.setText("Loading menu…");
        UiTasks.run(() -> {
            Restaurant value = onboardingService.getRestaurantForManager(manager.getId())
                    .orElseThrow(() -> new IllegalStateException("No restaurant is linked to this manager account."));
            return new Snapshot(value, List.copyOf(menuService.getMenuForRestaurant(value.getId())));
        }, snapshot -> {
            if (!currentSession() || request != revision) return;
            try {
                List<CardEntry> entries = new ArrayList<>();
                for (MenuItem item : snapshot.items()) entries.add(buildCard(item));
                restaurant = snapshot.restaurant();
                restaurantOpen = restaurant.isOpen();
                restName.setText(restaurant.getName());
                cards.clear();
                cards.addAll(entries);
                loaded = true;
                loading = false;
                statusLabel.setText("");
                updateRestaurantStatus();
                applyFilter();
                controls();
            } catch (IOException error) {
                loading = false;
                loadFailed();
            }
        }, error -> {
            if (!currentSession() || request != revision) return;
            loading = false;
            loadFailed();
        });
    }

    private void loadFailed() {
        statusLabel.setText("Could not load the menu. Use Refresh to retry.");
        if (!loaded) {
            resultsLabel.setText("");
            itemsContainer.getChildren().setAll(emptyPanel("Menu unavailable", "Check the connection, then try Refresh.", false));
        }
        controls();
    }

    private CardEntry buildCard(MenuItem item) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/MenuItemCardManager.fxml"));
        Parent card = loader.load();
        loader.<MenuItemCardManagerController>getController().init(item, menuService, new MenuItemCardManagerController.Listener() {
            @Override public void onEditRequested(MenuItem value) { openForm(value); }
            @Override public void onItemRemoved(MenuItem value) {
                cards.removeIf(entry -> Objects.equals(entry.item().getId(), value.getId()));
                applyFilter();
                statusLabel.setText("Menu item removed.");
            }
            @Override public void onAvailabilityChanged(MenuItem value) {
                for (int i = 0; i < cards.size(); i++) {
                    CardEntry entry = cards.get(i);
                    if (Objects.equals(entry.item().getId(), value.getId())) cards.set(i, new CardEntry(value, entry.node()));
                }
                applyFilter();
                statusLabel.setText("Item availability updated.");
            }
            @Override public void onBusyChanged(boolean busy) { mutating = busy; controls(); }
            @Override public void onFailure(String message) { statusLabel.setText(message); }
        });
        return new CardEntry(item, card);
    }

    private void applyFilter() {
        if (!loaded) return;
        String query = searchBar.getText().trim().toLowerCase(Locale.ROOT);
        List<Node> visible = new ArrayList<>();
        long available = cards.stream().filter(entry -> entry.item().isAvailable()).count();
        for (CardEntry entry : cards) {
            MenuItem item = entry.item();
            String description = item.getDescription() == null ? "" : item.getDescription();
            boolean match = (item.getName() + " " + description).toLowerCase(Locale.ROOT).contains(query)
                    && (!availableFilter.isSelected() || item.isAvailable())
                    && (!unavailableFilter.isSelected() || !item.isAvailable());
            if (match) visible.add(entry.node());
        }
        resultsLabel.setText(visible.size() + " of " + cards.size() + " items · " + available + " available");
        if (visible.isEmpty()) visible.add(cards.isEmpty()
                ? emptyPanel("Build your first menu", "Add a dish, a drink, or something customers will love.", true)
                : emptyPanel("No matching items", "Try a different search or availability filter.", false));
        itemsContainer.getChildren().setAll(visible);
    }

    private Node emptyPanel(String title, String message, boolean addButton) {
        VBox panel = new VBox(12);
        panel.getStyleClass().add("empty-panel");
        Label heading = new Label(title);
        heading.getStyleClass().add("item-title");
        Label body = new Label(message);
        body.setWrapText(true);
        body.getStyleClass().add("muted");
        panel.getChildren().addAll(heading, body);
        if (addButton) {
            Button add = new Button("+ Add menu item");
            add.getStyleClass().add("primary-button");
            add.setOnAction(event -> openForm(null));
            panel.getChildren().add(add);
        }
        return panel;
    }

    @FXML private void newItemAction() { openForm(null); }

    private void openForm(MenuItem original) {
        if (!loaded || loading || mutating || formOpen || !currentSession()) return;
        formOpen = true;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/MenuItemForm.fxml"));
            Parent content = loader.load();
            MenuItemFormController controller = loader.getController();
            controller.init(menuService, restaurant.getId(), original, this::loadMenu);
            ModalDialogs.createAdaptive(newItemBtn, content, original == null ? "Add menu item" : "Edit menu item",
                    controller::isSaving).showAndWait();
            controller.dispose();
        } catch (IOException error) {
            statusLabel.setText("Could not open the menu item form. Please try again.");
        } finally { formOpen = false; }
    }

    @FXML private void openCloseToggleAction() {
        MenuDisplay.restaurant(openCloseToggle, restaurantOpen);
        if (!loaded || loading || mutating || !currentSession()) return;
        boolean next = !restaurantOpen;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/RestaurantStatusDialog.fxml"));
            Parent content = loader.load();
            ((Label)loader.getNamespace().get("subjectLabel")).setText(restaurant.getName());
            Button confirm = (Button)loader.getNamespace().get("submitButton");
            if (next) {
                confirm.getStyleClass().remove("danger-button");
                confirm.getStyleClass().add("primary-button");
            }
            loader.<ConfirmationDialogController>getController().initializeData(
                    next ? "Open for new orders?" : "Close for new orders?",
                    next ? "Customers will be able to place new orders for available menu items."
                            : "Customers will not be able to place new orders while the restaurant is closed.",
                    next ? "Open restaurant" : "Close restaurant", () -> saveRestaurantStatus(next));
            ModalDialogs.create(openCloseToggle, content, "Restaurant status", () -> false).showAndWait();
        } catch (IOException error) {
            statusLabel.setText("Could not open the restaurant-status confirmation.");
        }
    }

    private void saveRestaurantStatus(boolean next) {
        if (mutating || !currentSession()) return;
        mutating = true;
        controls();
        statusLabel.setText("Updating restaurant status…");
        UiTasks.run(() -> { onboardingService.setRestaurantOpen(restaurant.getId(), next); return next; }, value -> {
            if (!currentSession()) return;
            restaurantOpen = value;
            mutating = false;
            updateRestaurantStatus();
            controls();
            statusLabel.setText("Restaurant status updated.");
        }, error -> {
            if (!currentSession()) return;
            mutating = false;
            updateRestaurantStatus();
            controls();
            statusLabel.setText("Could not update restaurant status. Please refresh before trying again.");
        });
    }

    private void updateRestaurantStatus() {
        MenuDisplay.restaurant(openCloseToggle, restaurantOpen);
        restaurantStatusHint.setText(restaurantOpen ? "Customers can place new orders."
                : "New orders are paused. You can still manage your menu.");
    }

    private void controls() {
        boolean busy = loading || mutating;
        newItemBtn.setDisable(busy || !loaded);
        openCloseToggle.setDisable(busy || !loaded);
        refreshMenuButton.setDisable(busy);
        itemsContainer.setDisable(busy);
        searchBar.setDisable(!loaded);
        for (ToggleButton button : new ToggleButton[]{allFilter, availableFilter, unavailableFilter}) button.setDisable(!loaded);
    }
}
