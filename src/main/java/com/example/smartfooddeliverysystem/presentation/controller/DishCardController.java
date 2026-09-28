package com.example.smartfooddeliverysystem.presentation.controller;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

public class DishCardController {
    @FXML private Label DishName;
    @FXML private Label DishPrice;
    @FXML private ImageView dishImage;
    @FXML private Button addButton;
    @FXML private Button removeButton;

    private MenuItem menuItem;
    
    public void setData(MenuItem menuItem)
    {
        this.menuItem = menuItem;
        DishName.setText(menuItem.getName() != null ? menuItem.getName() : "Item");
        DishPrice.setText(menuItem.getPrice() != null ? "$" + menuItem.getPrice().toString() : "$0.00");

        if (menuItem.getImageUrl() != null && !menuItem.getImageUrl().isBlank()) {
            try {
                dishImage.setImage(new Image(menuItem.getImageUrl(), true));
            } catch (Exception e) {
                dishImage.setImage(null);
            }
        }
    }
}
