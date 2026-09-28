package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.repository.RestaurantRepositoryPostgres;
import com.example.smartfooddeliverysystem.service.RestaurantCatalogService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;
import java.io.IOException;
import java.util.List;

public class RestuarentsController {
    @FXML
    private TilePane restaurantTilePane;

    @FXML
    private TextField searchTextField;

    @FXML
    private Button searchButton;

    private RestaurantCatalogService restaurantCatalogService;

    private Consumer<Restaurant> onRestaurantSelectedHandler;
    public void setOnRestaurantSelected(Consumer<Restaurant> handler) {
        this.onRestaurantSelectedHandler = handler;
    }

    @FXML
    public void initialize() {

        RestaurantRepositoryPostgres repository = new RestaurantRepositoryPostgres();
        this.restaurantCatalogService = new RestaurantCatalogService(repository);

        if (searchTextField != null) {
            searchTextField.textProperty().addListener((observable, oldValue, newValue) -> {
                filterAndDisplay(newValue);
            });
        }

        loadAvailableRestaurants();


    }

    public void loadAvailableRestaurants() {
        List<Restaurant> openRestaurants = restaurantCatalogService.getAvailableRestaurants();
        renderCards(openRestaurants);
    }

    private void filterAndDisplay(String query) {
        List<Restaurant> filtered = restaurantCatalogService.searchAvailableRestaurants(query);
        renderCards(filtered);
    }

    @FXML
    private void onSearchClicked() {
        if (searchTextField != null) {
            filterAndDisplay(searchTextField.getText());
        }
    }

    private void renderCards(List<Restaurant> restaurants) {
        if (restaurantTilePane != null) {
            restaurantTilePane.getChildren().clear();

            for (Restaurant restaurant : restaurants) {

                if (!restaurant.isOpen()) {
                    continue;
                }

                try {
                    FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/restuarents_cards.fxml"));
                    VBox cardNode = loader.load();

                    RestuarentCardController cardController = loader.getController();
                    cardController.setData(restaurant);


                    cardController.setOnCardClicked(selectedRestaurant -> {
                        if (onRestaurantSelectedHandler != null) {
                            onRestaurantSelectedHandler.accept(selectedRestaurant);
                        }
                    });



                    restaurantTilePane.getChildren().add(cardNode);

                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }


//    //  temporary for testing the clicking will be changed when menu is ready
//    private void openRestaurantMenu(Restaurant selectedRestaurant) {
////       System.out.println("Opening menu for restaurant: " + selectedRestaurant.getName());
//
//    }




}
