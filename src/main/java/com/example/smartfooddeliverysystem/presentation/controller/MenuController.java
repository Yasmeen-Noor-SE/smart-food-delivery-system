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
import java.util.List;

public class MenuController {
    @FXML
    private TilePane menuTilePane;

    @FXML
    private Button backButton;
    @FXML private TextField searchTextField;
    private final MenuItemRepository menuItemRepository = new MenuItemRepositoryPostgres();
    private Runnable onBackCallback;

    public void setOnBackCallback(Runnable onBackCallback) {
        this.onBackCallback = onBackCallback;
    }

    public void loadMenuForRestaurant(Restaurant restaurant) {
        if (menuTilePane != null) {
            menuTilePane.getChildren().clear();


            List<MenuItem> items = menuItemRepository.findAvailableByRestaurantId(restaurant.getId());

            for (MenuItem item : items) {
                try {
                    FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/DishCard.fxml"));
                    VBox dishCardNode = loader.load();

                    DishCardController cardController = loader.getController();
                    cardController.setData(item);

                    menuTilePane.getChildren().add(dishCardNode);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    @FXML
    private void onBackClicked(ActionEvent event) {
        if (onBackCallback != null) {
            onBackCallback.run();
        }
    }
}
