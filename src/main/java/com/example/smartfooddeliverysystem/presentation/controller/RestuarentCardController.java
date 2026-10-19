package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDisplay;
import com.example.smartfooddeliverysystem.presentation.util.MenuDisplay;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import java.util.function.Consumer;

public class RestuarentCardController {
    @FXML private VBox cardContainer;
    @FXML private ImageView PhotoOfTheRestaurant;
    @FXML private Node restaurantPlaceholder;
    @FXML private Label nameLabel,locationLabel,minimumLabel;
    private Restaurant restaurant;
    private Consumer<Restaurant> selected=r->{};
    @FXML private void initialize(){
        cardContainer.setOnMouseClicked(event->{
            Node target=event.getTarget() instanceof Node?(Node)event.getTarget():null;
            while(target!=null&&target!=cardContainer){if(target instanceof Button)return;target=target.getParent();}
            openMenuAction();
        });
    }
    public void setData(Restaurant restaurant){
        this.restaurant=restaurant;
        nameLabel.setText(restaurant.getName()==null?"Restaurant":restaurant.getName());
        locationLabel.setText(CustomerBrowseDisplay.address(restaurant));
        minimumLabel.setText("Minimum order "+CustomerBrowseDisplay.money(restaurant.getMinimumOrderValue()));
        MenuDisplay.image(PhotoOfTheRestaurant,restaurantPlaceholder,restaurant.getIconUrl());
    }
    public void setOnCardClicked(Consumer<Restaurant> selected){this.selected=selected;}
    @FXML private void openMenuAction(){if(restaurant!=null)selected.accept(restaurant);}
}
