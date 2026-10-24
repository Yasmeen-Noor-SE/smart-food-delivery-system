package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.delivery.DriverSelectionStrategy;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.exception.DriverValidationException;
import java.util.Objects;
public final class DeliveryAssignmentService {
    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final DeliveryAssignmentRepository assignments;
    public DeliveryAssignmentService(DriverRepository drivers,OrderRepository orders,RestaurantRepository restaurants,DeliveryAssignmentRepository assignments){
        this.orders=Objects.requireNonNull(orders);this.restaurants=Objects.requireNonNull(restaurants);this.assignments=Objects.requireNonNull(assignments);
    }
    public Driver assignDriver(User actor,Long orderId,DriverSelectionStrategy strategy){
        if(actor==null || actor.getId()==null || !actor.isActive() || (actor.getRole()!=Role.ADMIN && actor.getRole()!=Role.MANAGER))throw new DriverValidationException("An active admin or restaurant manager is required");
        if(orderId==null || orderId<=0 || strategy==null)throw new DriverValidationException("Order and selection strategy are required");
        Order order=orders.findById(orderId).orElseThrow(()->new DriverValidationException("Order not found"));
        var restaurant=restaurants.findById(order.getRestaurantId()).orElseThrow(()->new DriverValidationException("Restaurant not found"));
        if(actor.getRole()==Role.MANAGER && !actor.getId().equals(restaurant.getManagerId()))throw new DriverValidationException("You cannot assign another restaurant's order");
        if(actor.getRole()==Role.MANAGER && restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus.APPROVED)throw new DriverValidationException("Your restaurant must be approved before assigning drivers");
        if(order.getDriverId()!=null)throw new DriverValidationException("Order already has a driver");
        if(order.getStatus()!=OrderStatus.READY)throw new DriverValidationException("Only Ready orders can receive a driver");
        return assignments.assignNext(strategy,orderId).orElseThrow(()->new DriverValidationException("No suitable driver is available, an earlier eligible order has priority, or the order changed. Refresh and retry.")).driver();
    }
}
