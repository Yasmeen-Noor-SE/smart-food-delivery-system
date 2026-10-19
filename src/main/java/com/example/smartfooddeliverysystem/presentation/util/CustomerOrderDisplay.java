package com.example.smartfooddeliverysystem.presentation.util;

import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryType;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import java.util.List;

public final class CustomerOrderDisplay {
    private CustomerOrderDisplay() { }
    public static String type(Order order){return order.getScheduledFor()!=null?"Scheduled":order.getPricing().deliveryType()==DeliveryType.EXPRESS?"Express":"Standard";}
    public static void status(Label label,OrderStatus status){
        label.setText(status.getDisplayName());label.getStyleClass().removeAll("pending","delivered","cancelled");
        if(status==OrderStatus.PENDING||status==OrderStatus.DELIVERED||status==OrderStatus.CANCELLED)label.getStyleClass().add(status.name().toLowerCase(java.util.Locale.ROOT));
    }
    public static void progress(Order order,ApplicationTime time,Label title,Label message,HBox steps){
        title.setText(switch(order.getStatus()){
            case PENDING->"Waiting for confirmation";case CONFIRMED->order.getScheduledFor()!=null?"Your scheduled order is confirmed":"Your order is confirmed";
            case PREPARING->"Preparing your meal";case READY->"Your meal is ready";case OUT_FOR_DELIVERY->"Your order is on the way";
            case DELIVERED->"Your order was delivered";case CANCELLED->"This order was cancelled";
        });
        message.setText(switch(order.getStatus()){
            case PENDING->"The restaurant has not confirmed your order yet.";
            case CONFIRMED->order.getScheduledFor()!=null&&!order.isReleased(time.now())?"The restaurant has accepted your order. Preparation opens at "+new TimeDisplay(time).orderDate(order.getPreparationReleaseAt())+".":"The restaurant has accepted your order.";
            case PREPARING->"The restaurant is preparing your order.";case READY->"Your order is ready and waiting for driver pickup.";
            case OUT_FOR_DELIVERY->"Your order has been handed to the driver for delivery.";case DELIVERED->"Delivery is complete. You can review the saved order details below.";
            case CANCELLED->"No further preparation or delivery will take place for this order.";
        });
        steps.getChildren().clear();CustomerBrowseDisplay.shown(steps,order.getStatus()!=OrderStatus.CANCELLED);
        if(order.getStatus()==OrderStatus.CANCELLED)return;
        List<OrderStatus> statuses=List.of(OrderStatus.PENDING,OrderStatus.CONFIRMED,OrderStatus.PREPARING,OrderStatus.READY,OrderStatus.OUT_FOR_DELIVERY,OrderStatus.DELIVERED);
        String[] captions={"Placed","Confirmed","Preparing","Ready","On the way","Delivered"};int current=statuses.indexOf(order.getStatus());
        for(int i=0;i<statuses.size();i++){
            VBox step=new VBox(7);step.setAlignment(Pos.CENTER);step.setMinWidth(0);step.setMaxWidth(Double.MAX_VALUE);step.getStyleClass().add("progress-step");HBox.setHgrow(step,Priority.ALWAYS);
            Label dot=new Label(i<current?"✓":Integer.toString(i+1));dot.getStyleClass().add("step-circle");if(i<current)dot.getStyleClass().add("complete");if(i==current)dot.getStyleClass().add("current");
            Label caption=new Label(captions[i]);caption.getStyleClass().add("step-label");step.getChildren().addAll(dot,caption);steps.getChildren().add(step);
        }
    }
}
