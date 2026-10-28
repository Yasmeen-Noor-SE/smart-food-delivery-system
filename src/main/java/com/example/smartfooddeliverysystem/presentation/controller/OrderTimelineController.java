package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.presentation.util.ModalDialogs;
import com.example.smartfooddeliverysystem.presentation.util.TimeDisplay;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

public class OrderTimelineController {
    @FXML private Label dialogTitle,dialogMessage;
    @FXML private VBox timelineRows;
    @FXML private Button submitButton,cancelButton;
    public void initializeData(Order order,ApplicationTime time){
        dialogTitle.setText("Order #"+order.getId()+" timeline");
        dialogMessage.setText("Current status: "+order.getStatus().getDisplayName()+" · "+time.zone());
        cancelButton.setVisible(false);cancelButton.setManaged(false);
        TimeDisplay display=new TimeDisplay(time);timelineRows.getChildren().clear();
        row("Order placed",display.orderDate(order.getCreatedAt()));
        if(order.getType()==OrderType.SCHEDULED){
            row("Confirmation opens",display.orderDate(order.getConfirmationOpenAt()));
            row("Preparation opens",display.orderDate(order.getPreparationReleaseAt()));
            row("Requested delivery",display.orderDate(order.getScheduledFor()));
        }else row("Delivery option",order.getType().name());
        row("Progress",order.getStatus().getDisplayName()+" — only the placement time and scheduling windows are recorded here.");
    }
    private void row(String title,String value){
        Label heading=new Label(title);heading.getStyleClass().add("section-title");
        Label text=new Label(value);text.setWrapText(true);text.getStyleClass().add("muted");
        timelineRows.getChildren().add(new VBox(6,heading,text));
    }
    @FXML private void closeAction(){ModalDialogs.close(submitButton);}
    @FXML private void submitAction(){closeAction();}
}
