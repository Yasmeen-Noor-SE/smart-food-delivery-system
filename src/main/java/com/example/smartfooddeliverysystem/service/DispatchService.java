package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;

import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.dto.*;
import java.util.*;
import java.util.logging.*;

public final class DispatchService {
    private static final Logger LOG=Logger.getLogger(DispatchService.class.getName());
    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurants;
    private final DeliveryRepository deliveryRepository;
    private final SettingsRepository settings;
    private DriverSelectionStrategy driverSelectionStrategy=new NearestDriverStrategy();
    public DispatchService(OrderRepository orders,RestaurantRepository restaurants,DeliveryRepository deliveries,SettingsRepository settings) { this.orderRepository=Objects.requireNonNull(orders);this.restaurants=Objects.requireNonNull(restaurants);this.deliveryRepository=Objects.requireNonNull(deliveries);this.settings=Objects.requireNonNull(settings); }
    public synchronized void setDriverSelectionStrategy(DriverSelectionStrategy strategy) {
        driverSelectionStrategy = Objects.requireNonNull(strategy, "Driver selection strategy is required");
    }
    public synchronized Optional<Driver> selectDriver(List<Driver> drivers, double latitude, double longitude) {
        return driverSelectionStrategy.select(drivers, latitude, longitude);
    }
    public synchronized Driver assignDriver(User actor,Long orderId,DriverSelectionStrategy strategy){
        if(actor==null || actor.getId()==null || !actor.isActive() || (actor.getRole()!=Role.ADMIN && actor.getRole()!=Role.MANAGER))throw new IllegalArgumentException("An active admin or restaurant manager is required");
        if(orderId==null || orderId<=0 || strategy==null)throw new IllegalArgumentException("Order and selection strategy are required");
        Order order=orderRepository.findById(orderId).orElseThrow(()->new IllegalArgumentException("Order not found"));
        var restaurant=restaurants.findById(order.getRestaurantId()).orElseThrow(()->new IllegalArgumentException("Restaurant not found"));
        if(actor.getRole()==Role.MANAGER && !actor.getId().equals(restaurant.getManagerId()))throw new IllegalArgumentException("You cannot assign another restaurant's order");
        if(actor.getRole()==Role.MANAGER && restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus.APPROVED)throw new IllegalArgumentException("Your restaurant must be approved before assigning drivers");
        if(order.getDriverId()!=null)throw new IllegalArgumentException("Order already has a driver");
        if(order.getStatus()!=OrderStatus.READY)throw new IllegalArgumentException("Only Ready orders can receive a driver");
        setDriverSelectionStrategy(strategy);
        return deliveryRepository.assignNext(this::selectDriver,orderId).orElseThrow(()->new IllegalArgumentException("No suitable driver is available, an earlier eligible order has priority, or the order changed. Refresh and retry.")).driver();
    }
    public synchronized int processWaitingOrders(){
        setDriverSelectionStrategy(settings.getStrategy().createStrategy());
        DriverSelectionStrategy strategy = this::selectDriver;
        int count=0;
        while(deliveryRepository.assignNext(strategy,null).isPresent())count++;
        return count;
    }
    public AssignmentStrategyType getStrategy(User admin) { requireAdmin(admin); return settings.getStrategy(); }
    public DeliveryOperationResult<AssignmentStrategyType> setStrategy(User admin, AssignmentStrategyType strategy) {
        requireAdmin(admin);
        if(strategy==null) throw new IllegalArgumentException("Choose an assignment strategy");
        settings.setStrategy(strategy);
        return new DeliveryOperationResult<>(strategy,processQueueAfterCommit());
    }
    public String retryDispatch(User actor) {
        if(actor==null || actor.getId()==null || !actor.isActive() || (actor.getRole()!=Role.ADMIN && actor.getRole()!=Role.MANAGER))
            throw new IllegalArgumentException("An active manager or admin is required");
        if(actor.getRole()==Role.MANAGER) {
            var restaurant=restaurants.findByManagerId(actor.getId()).orElseThrow(()->new IllegalArgumentException("Restaurant not found"));
            requireApproved(restaurant);
        }
        return tryProcessQueue();
    }
    public String recoverWaitingOrders() { return tryProcessQueue(); }
    String processQueueAfterCommit() {
        String warning=tryProcessQueue();
        return warning==null?null:"The change was saved. " + warning;
    }
    private String tryProcessQueue() {
        try { processWaitingOrders(); return null; }
        catch(RuntimeException e) {
            LOG.log(Level.WARNING,"Automatic dispatch failed; Ready orders remain queued",e);
            return "Automatic assignment could not finish. Ready orders remain queued; use Refresh to retry.";
        }
    }
    private void requireApproved(com.example.smartfooddeliverysystem.model.restaurant.Restaurant restaurant) {
        if(restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus.APPROVED)
            throw new IllegalArgumentException("Your restaurant must be approved before managing deliveries");
    }
    private void requireAdmin(User admin) {
        if (admin == null || admin.getId() == null || !admin.isActive() || admin.getRole() != Role.ADMIN)
            throw new IllegalArgumentException("An active admin is required");
    }
}
