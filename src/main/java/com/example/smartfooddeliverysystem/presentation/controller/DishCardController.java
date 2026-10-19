package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDialogs;
import com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDisplay;
import com.example.smartfooddeliverysystem.presentation.util.MenuDisplay;
import com.example.smartfooddeliverysystem.service.CartService;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import java.util.function.BiConsumer;
import static com.example.smartfooddeliverysystem.presentation.util.CustomerBrowseDisplay.shown;

public class DishCardController {
    @FXML private Label DishName,DishPrice,dishDescription,quantityLabel;
    @FXML private ImageView dishImage;
    @FXML private Node dishPlaceholder;
    @FXML private Button addItemButton,addButton,removeButton,detailsButton;
    @FXML private HBox quantityControls;
    private final CartService cart=CartService.getInstance();
    private MenuItem item;
    private BiConsumer<MenuItem,Integer> changed=(dish,quantity)->{};
    @FXML public void initialize(){
        addItemButton.setOnAction(e->addQuantity(1));addButton.setOnAction(e->addQuantity(1));
        removeButton.setOnAction(e->{if(item!=null){cart.updateQuantity(item.getId(),Math.max(0,quantity()-1));notifyChanged();}});
        detailsButton.setOnAction(e->{if(item!=null)CustomerBrowseDialogs.dish(detailsButton,item,this::addQuantity);});
    }
    public void setData(MenuItem item){setData(item,null);}
    public void setData(MenuItem item,BiConsumer<MenuItem,Integer> changed){
        this.item=item;this.changed=changed==null?(dish,quantity)->{}:changed;
        DishName.setText(item.getName()==null?"Dish":item.getName());DishPrice.setText(CustomerBrowseDisplay.money(item.getPrice()));
        dishDescription.setText(item.getDescription()==null?"":item.getDescription());
        MenuDisplay.image(dishImage,dishPlaceholder,item.getImageUrl());refreshQuantity();
    }
    private int quantity(){return item==null?0:cart.getItems().stream().filter(i->i.getMenuItem().getId().equals(item.getId())).mapToInt(i->i.getQuantity()).findFirst().orElse(0);}
    private void addQuantity(int amount){
        if(item==null||amount<1||!item.isAvailable()||!item.isActive())return;
        if(!cart.isEmpty()&&!item.getRestaurantId().equals(cart.getRestaurantId())){
            CustomerBrowseDialogs.confirm(addItemButton,"SwitchRestaurantDialog","Start a new basket?","Your basket contains dishes from another restaurant. Adding this dish will clear the current basket.","Clear & continue",()->{cart.clearCart();addQuantity(amount);});return;
        }
        if(amount>Integer.MAX_VALUE-quantity())return;
        cart.addItem(item,amount);notifyChanged();
    }
    private void notifyChanged(){refreshQuantity();changed.accept(item,quantity());}
    public void refreshQuantity(){
        int quantity=quantity();quantityLabel.setText(Integer.toString(quantity));shown(addItemButton,quantity==0);shown(quantityControls,quantity>0);
        boolean unavailable=item==null||!item.isAvailable()||!item.isActive();addItemButton.setDisable(unavailable);addButton.setDisable(unavailable||quantity==Integer.MAX_VALUE);removeButton.setDisable(quantity==0);
        if(item!=null){addItemButton.setAccessibleText("Add "+item.getName()+" to basket");addButton.setAccessibleText("Increase quantity of "+item.getName());removeButton.setAccessibleText("Decrease quantity of "+item.getName());}
    }
    public void resetQuantity(){refreshQuantity();}
}
