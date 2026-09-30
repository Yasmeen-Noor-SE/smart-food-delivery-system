package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.repository.MenuItemRepository;
import com.example.smartfooddeliverysystem.repository.MenuItemRepositoryPostgres;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.control.TextField;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

public class MenuController {
    @FXML
    private TilePane menuTilePane;


    @FXML
    private TextField searchTextField;
    private final MenuItemRepository menuItemRepository = new MenuItemRepositoryPostgres();
    //private Runnable onBackCallback;
    private BiConsumer<MenuItem, Integer> onQuantityChangedListener;
    private List<MenuItem> allMenuItems = new ArrayList<>();

    @FXML
    public void initialize() {
        if (searchTextField != null) {
            searchTextField.textProperty().addListener((observable, oldValue, newValue) -> {
                filterMenuItems(newValue);
            });
        }
    }

    //  Preserved original method signature for backward compatibility
    public void loadMenuForRestaurant(Restaurant restaurant) {
        loadMenuForRestaurant(restaurant, null);
    }
    public void loadMenuForRestaurant(Restaurant restaurant, BiConsumer<MenuItem, Integer> listener) {
        if (restaurant == null || menuTilePane == null) return;


        this.onQuantityChangedListener = listener;
        this.allMenuItems = menuItemRepository.findAvailableByRestaurantId(restaurant.getId());

        renderMenuItems(allMenuItems);
    }
    @FXML
    private void onSearchClicked(ActionEvent event) {
        if (searchTextField != null) {
            filterMenuItems(searchTextField.getText());
        }
    }

    private void filterMenuItems(String query) {
        if (query == null || query.trim().isEmpty()) {
            renderMenuItems(allMenuItems);
            return;
        }

        String lowerCaseQuery = query.trim().toLowerCase();
        List<MenuItem> filteredList = new ArrayList<>();

        for (MenuItem item : allMenuItems) {
            if (item.getName() != null && item.getName().toLowerCase().contains(lowerCaseQuery)) {
                filteredList.add(item);
            }
        }
        renderMenuItems(filteredList);
    }

    private void renderMenuItems(List<MenuItem> items) {
        if (menuTilePane == null) return;

        menuTilePane.getChildren().clear();

        for (MenuItem item : items) {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/DishCard.fxml"));
                VBox dishCardNode = loader.load();

                DishCardController cardController = loader.getController();
                cardController.setData(item, onQuantityChangedListener);


                menuTilePane.getChildren().add(dishCardNode);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
    public void resetAllQuantities() {
        renderMenuItems(allMenuItems);
    }

}
