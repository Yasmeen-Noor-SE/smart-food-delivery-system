package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.payment.Payment;
import com.example.smartfooddeliverysystem.presentation.util.*;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.function.Consumer;

public class CustomerOrdersCardController {
    static String type(Order order){return order.getScheduledFor()!=null?"Scheduled":order.getPricing().deliveryType()==OrderType.EXPRESS?"Express":"Standard";}
    static void status(Label label,OrderStatus status){
        label.setText(status.getDisplayName());label.getStyleClass().removeAll("pending","delivered","cancelled");
        if(status==OrderStatus.PENDING||status==OrderStatus.DELIVERED||status==OrderStatus.CANCELLED)label.getStyleClass().add(status.name().toLowerCase(java.util.Locale.ROOT));
    }

    @FXML private Label orderReference,restaurantNameLabel,dateLabel,totalAmountLabel,statusLabel,scheduleLabel,paymentStatusLabel,deliveryTypeLabel;
    private Order order;
    private Consumer<Order> select=ignored->{};
    private TimeDisplay time=new TimeDisplay(ApplicationTime.system());
    public void setTime(ApplicationTime time){this.time=new TimeDisplay(time);}
    public void setOrderData(Order order,String restaurant,Consumer<Order> select){
        this.order=order;this.select=select;orderReference.setText("#"+order.getId());restaurantNameLabel.setText(restaurant==null?"Restaurant #"+order.getRestaurantId():restaurant);
        dateLabel.setText("Placed: "+time.orderDate(order.getCreatedAt()));totalAmountLabel.setText(ViewSupport.money(order.getTotalAmount()));
        status(statusLabel,order.getStatus());deliveryTypeLabel.setText(type(order));
        ViewSupport.shown(scheduleLabel,order.getScheduledFor()!=null);scheduleLabel.setText(order.getScheduledFor()==null?"":"Requested: "+time.orderDate(order.getScheduledFor()));setPayment(null,false);
    }
    public void setPayment(Payment payment,boolean available){PaymentDisplay.badge(paymentStatusLabel,payment,available);}
    @FXML private void handleViewDetails(){if(order!=null)select.accept(order);}
}
