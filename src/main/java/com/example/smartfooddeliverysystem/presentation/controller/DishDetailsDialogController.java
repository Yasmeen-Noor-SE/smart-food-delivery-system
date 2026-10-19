package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDisplay;
import com.example.smartfooddeliverysystem.presentation.util.MenuDisplay;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import java.math.BigDecimal;
import java.util.function.IntConsumer;

public class DishDetailsDialogController {
    @FXML private Label dishName,description,price,quantityLabel;
    @FXML private ImageView dishImage;
    @FXML private Node dishPlaceholder;
    @FXML private Button removeButton,addButton,confirmButton;
    private int quantity=1;
    private MenuItem item;
    private IntConsumer add=amount->{};
    public void initializeData(MenuItem item,IntConsumer add){
        this.item=item;this.add=add;dishName.setText(item.getName());
        description.setText(item.getDescription()==null||item.getDescription().isBlank()?"No description provided.":item.getDescription());
        price.setText(CustomerBrowseDisplay.money(item.getPrice()));MenuDisplay.image(dishImage,dishPlaceholder,item.getImageUrl());update();
    }
    private void update(){quantityLabel.setText(Integer.toString(quantity));removeButton.setDisable(quantity<=1);addButton.setDisable(quantity==Integer.MAX_VALUE);confirmButton.setDisable(!item.isActive()||!item.isAvailable());confirmButton.setText("Add to basket · "+CustomerBrowseDisplay.money(item.getPrice().multiply(BigDecimal.valueOf(quantity))));}
    @FXML private void removeAction(){quantity=Math.max(1,quantity-1);update();}
    @FXML private void addAction(){if(quantity<Integer.MAX_VALUE)quantity++;update();}
    @FXML private void closeAction(){ModalDialogs.close(confirmButton);}
    @FXML private void confirmAction(){if(confirmButton.isDisabled())return;closeAction();add.accept(quantity);}
}
