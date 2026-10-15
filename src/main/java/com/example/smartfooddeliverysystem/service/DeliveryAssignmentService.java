package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.delivery.DriverSelectionStrategy;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.exception.DriverValidationException;
import com.example.smartfooddeliverysystem.service.DriverPolicyValidator;
import java.util.*;

public class DeliveryAssignmentService {
    private final DriverRepository drivers;
    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final DeliveryAssignmentRepository assignments;
    public DeliveryAssignmentService(DriverRepository drivers, OrderRepository orders,
                                     RestaurantRepository restaurants, DeliveryAssignmentRepository assignments) {
        this.drivers=Objects.requireNonNull(drivers); this.orders=Objects.requireNonNull(orders);
        this.restaurants=Objects.requireNonNull(restaurants); this.assignments=Objects.requireNonNull(assignments);
    }
    public Driver assignDriver(User actor, Long orderId, DriverSelectionStrategy strategy) {
        if (actor == null || actor.getId() == null || !actor.isActive()
                || (actor.getRole()!=Role.ADMIN && actor.getRole()!=Role.MANAGER))
            throw new DriverValidationException("An active admin or restaurant manager is required");
        if (orderId == null || orderId<=0 || strategy == null) throw new DriverValidationException("Order and selection strategy are required");
        Order order=orders.findById(orderId).orElseThrow(() -> new DriverValidationException("Order not found"));
        Restaurant restaurant=restaurants.findById(order.getRestaurantId())
                .orElseThrow(() -> new DriverValidationException("Restaurant not found"));
        if (actor.getRole()==Role.MANAGER && !actor.getId().equals(restaurant.getManagerId()))
            throw new DriverValidationException("You cannot assign another restaurant's order");
        if (order.getDriverId()!=null) throw new DriverValidationException("Order already has a driver");
        if (order.getStatus()!=OrderStatus.READY)
            throw new DriverValidationException("Only Ready orders can receive a driver");
        List<Driver> candidates=new ArrayList<>(drivers.findAvailable());
        while (!candidates.isEmpty()) {
            Driver selected=strategy.select(List.copyOf(candidates),restaurant.getLatitude(),restaurant.getLongitude())
                    .orElseThrow(() -> new DriverValidationException("No eligible driver is available"));
            if (!selected.isAvailable() || candidates.stream().noneMatch(d -> d.getId().equals(selected.getId())))
                throw new DriverValidationException("Selection strategy returned an ineligible driver");
            try {
               
                DriverPolicyValidator.validateAssignment(
                        selected,
                        order,
                        selected.getLatitude(),
                        selected.getLongitude(),
                        restaurant.getLatitude(),
                        restaurant.getLongitude()
                );
            } catch (IllegalArgumentException e) {
                candidates.removeIf(d -> d.getId().equals(selected.getId()));
                continue;
            }
            if (assignments.tryAssign(orderId,selected.getId(),selected.getVersion())) {
                return new Driver(selected.getId(),selected.getFullName(),selected.getPhoneNumber(),selected.getLatitude(),
                        selected.getLongitude(),selected.getAverageSpeedKmh(),selected.getVehicleType(),
                        com.example.smartfooddeliverysystem.model.driver.DriverStatus.BUSY,true,selected.getVersion()+1,
                        selected.getCreatedAt(),null,selected.getBaseLatitude(),selected.getBaseLongitude());
            }
            candidates.removeIf(d -> d.getId().equals(selected.getId()));
        }
        throw new DriverValidationException("No available driver could be assigned, or the order changed. Refresh and retry.");
    }
}
