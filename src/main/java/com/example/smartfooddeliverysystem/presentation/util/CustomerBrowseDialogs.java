package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.presentation.controller.ConfirmationDialogController;
import com.example.smartfooddeliverysystem.presentation.controller.DishDetailsDialogController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import java.io.IOException;
import java.util.function.IntConsumer;

public final class CustomerBrowseDialogs {
    private CustomerBrowseDialogs() { }
    public static void confirm(Node owner,String view,String title,String message,String action,Runnable confirmed){
        try{
            FXMLLoader loader=new FXMLLoader(CustomerBrowseDialogs.class.getResource("/views/"+view+".fxml"));Parent root=loader.load();
            loader.<ConfirmationDialogController>getController().initializeData(title,message,action,confirmed);
            ModalDialogs.createAdaptive(owner,root,title,()->false).showAndWait();
        }catch(IOException error){failure(owner);}
    }
    public static void dish(Node owner,MenuItem item,IntConsumer add){
        try{
            FXMLLoader loader=new FXMLLoader(CustomerBrowseDialogs.class.getResource("/views/DishDetailsDialog.fxml"));Parent root=loader.load();
            loader.<DishDetailsDialogController>getController().initializeData(item,add);
            ModalDialogs.createAdaptive(owner,root,"Dish details",()->false).showAndWait();
        }catch(IOException error){failure(owner);}
    }
    private static void failure(Node owner){
        Alert alert=new Alert(Alert.AlertType.ERROR,"Unable to open this dialog. Please try again.");alert.setHeaderText(null);
        if(owner.getScene()!=null)alert.initOwner(owner.getScene().getWindow());alert.showAndWait();
    }
}
