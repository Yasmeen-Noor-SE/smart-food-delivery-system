package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.presentation.controller.*;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import java.io.IOException;

public final class OrderDialogs {
    private OrderDialogs(){}
    public static void timeline(Node owner,Order order,ApplicationTime time){
        try {
            FXMLLoader loader=new FXMLLoader(OrderDialogs.class.getResource("/views/OrderTimelineDialog.fxml"));Parent root=loader.load();
            loader.<OrderTimelineController>getController().initializeData(order,time);
            ModalDialogs.createAdaptive(owner,root,"Order timeline",()->false).showAndWait();
        }catch(IOException e){new Alert(Alert.AlertType.ERROR,"Unable to open the order timeline.").showAndWait();}
    }
    public static void confirm(Node owner,String title,String message,String action,Runnable confirmed){
        try {
            FXMLLoader loader=new FXMLLoader(OrderDialogs.class.getResource("/views/ConfirmationDialog.fxml"));Parent root=loader.load();
            loader.<ConfirmationDialogController>getController().initializeData(title,message,action,confirmed);
            ModalDialogs.createAdaptive(owner,root,title,()->false).showAndWait();
        }catch(IOException e){new Alert(Alert.AlertType.ERROR,"Unable to open the confirmation. Please retry.").showAndWait();}
    }
}
