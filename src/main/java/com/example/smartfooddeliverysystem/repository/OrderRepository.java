package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;

import java.util.List;
import java.util.Optional;

public interface OrderRepository {

    Order save(Order order);

    Optional<Order> findById(Long id);

    List<Order> findByCustomerId(Long customerId);

    List<Order> findByRestaurantId(Long restaurantId);

    void updateStatus(Long orderId, OrderStatus status);

    boolean updateStatusIfCurrent(Long orderId, OrderStatus expected, OrderStatus next);

    boolean updateStatusForManager(Long orderId, Long managerId, OrderStatus expected, OrderStatus next);
}
