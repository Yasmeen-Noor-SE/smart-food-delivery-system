package com.example.smartfooddeliverysystem.service;
import java.util.ConcurrentModificationException;
import com.example.smartfooddeliverysystem.model.user.User.Role;

import com.example.smartfooddeliverysystem.model.payment.*;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;

import java.util.*;

public class PaymentService {
    private final PaymentRepository payments;
    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final ApplicationTime time;
    public PaymentService(PaymentRepository payments,OrderRepository orders,RestaurantRepository restaurants,ApplicationTime time){
        this.payments=Objects.requireNonNull(payments);this.orders=Objects.requireNonNull(orders);this.restaurants=Objects.requireNonNull(restaurants);this.time=Objects.requireNonNull(time);
    }
    public Optional<Payment> getForOrder(User actor,Long orderId){
        Order order=requireOrder(actor,orderId);requireCanRead(actor,order);return payments.findByOrderId(orderId);
    }
    public List<Payment> getCustomerPayments(User customer){
        requireActive(customer);if(customer.getRole()!=Role.CUSTOMER)throw new IllegalArgumentException("An active customer is required");
        return payments.findByCustomerId(customer.getId());
    }
    public List<Payment> getManagerPayments(User manager){
        requireManager(manager);
        var restaurant=restaurants.findByManagerId(manager.getId()).orElseThrow(()->new IllegalArgumentException("No restaurant is linked to this manager"));
        requireApproved(restaurant);
        return payments.findByRestaurantId(restaurant.getId());
    }
    public Payment collectCashAndCompleteDelivery(User manager,Long orderId,java.math.BigDecimal cashReceived,boolean collectionConfirmed){
        requireManager(manager);
        if(!collectionConfirmed)throw new IllegalArgumentException("Confirm that the driver collected the cash and returned any change");
        Payment.money(cashReceived);
        Order order=requireOrder(manager,orderId);requireOwner(manager,order);
        if(order.getStatus()!=OrderStatus.OUT_FOR_DELIVERY || !order.canRecordDelivery())throw new IllegalArgumentException("Cash can only be collected for an Out for Delivery order with an assigned driver");
        Payment payment=payments.findByOrderId(orderId).orElseThrow(()->new IllegalArgumentException("Payment record is missing. Check migration 009 and refresh.") );
        if(payment.amountDue().compareTo(order.getTotalAmount())!=0)throw new IllegalArgumentException("Payment amount does not match the saved order total");
        payment.collect(cashReceived,manager.getId(),time.now());
        try{
            return payments.collectCashAndCompleteDelivery(orderId,manager.getId(),cashReceived);
        }catch(ConcurrentModificationException e){throw new IllegalArgumentException(e.getMessage(), e);}
    }
    private Order requireOrder(User actor,Long id){
        requireActive(actor);if(id==null || id<=0)throw new IllegalArgumentException("Invalid order ID");
        return orders.findById(id).orElseThrow(()->new IllegalArgumentException("Order not found"));
    }
    private void requireCanRead(User actor,Order order){
        if(actor.getRole()==Role.ADMIN)return;
        if(actor.getRole()==Role.CUSTOMER && actor.getId().equals(order.getCustomerId()))return;
        if(actor.getRole()==Role.MANAGER){requireOwner(actor,order);return;}
        throw new IllegalArgumentException("You cannot view another customer's payment");
    }
    private void requireOwner(User manager,Order order){
        var restaurant=restaurants.findById(order.getRestaurantId()).orElseThrow(()->new IllegalArgumentException("Restaurant not found"));
        if(!manager.getId().equals(restaurant.getManagerId()))throw new IllegalArgumentException("You cannot collect payment for another restaurant");
        requireApproved(restaurant);
    }
    private void requireApproved(com.example.smartfooddeliverysystem.model.restaurant.Restaurant restaurant){
        if(restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus.APPROVED)
            throw new IllegalArgumentException("Your restaurant must be approved before accessing payments");
    }
    private void requireManager(User actor){requireActive(actor);if(actor.getRole()!=Role.MANAGER)throw new IllegalArgumentException("An active restaurant manager is required");}
    private void requireActive(User actor){if(actor==null || actor.getId()==null || actor.getId()<=0 || !actor.isActive())throw new IllegalArgumentException("An active account is required");}
}
