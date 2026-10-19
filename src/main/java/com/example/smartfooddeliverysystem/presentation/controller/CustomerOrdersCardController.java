package com.example.smartfooddeliverysystem.presentation.controller;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.payment.Payment;
import com.example.smartfooddeliverysystem.presentation.util.*;
import com.example.smartfooddeliverysystem.service.ApplicationTime;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.function.Consumer;

public class CustomerOrdersCardController {
    @FXML private Label orderReference,restaurantNameLabel,dateLabel,totalAmountLabel,statusLabel,scheduleLabel,paymentStatusLabel,deliveryTypeLabel;
    private Order order;
    private Consumer<Order> select=ignored->{};
    private TimeDisplay time=new TimeDisplay(ApplicationTime.system());
    public void setTime(ApplicationTime time){this.time=new TimeDisplay(time);}
    public void setOrderData(Order order,String restaurant,Consumer<Order> select,Consumer<Order> cancel){setOrderData(order,restaurant,select);}
    public void setOrderData(Order order,String restaurant,Consumer<Order> select){
        this.order=order;this.select=select;orderReference.setText("#"+order.getId());restaurantNameLabel.setText(restaurant==null?"Restaurant #"+order.getRestaurantId():restaurant);
        dateLabel.setText("Placed: "+time.orderDate(order.getCreatedAt()));totalAmountLabel.setText(CustomerBrowseDisplay.money(order.getTotalAmount()));
        CustomerOrderDisplay.status(statusLabel,order.getStatus());deliveryTypeLabel.setText(CustomerOrderDisplay.type(order));
        CustomerBrowseDisplay.shown(scheduleLabel,order.getScheduledFor()!=null);scheduleLabel.setText(order.getScheduledFor()==null?"":"Requested: "+time.orderDate(order.getScheduledFor()));setPayment(null,false);
    }
    public void setPayment(Payment payment,boolean available){PaymentDisplay.badge(paymentStatusLabel,payment,available);}
    @FXML private void handleViewDetails(){if(order!=null)select.accept(order);}
}
