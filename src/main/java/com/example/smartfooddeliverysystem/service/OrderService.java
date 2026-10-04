package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.repository.MenuItemRepository;
import com.example.smartfooddeliverysystem.repository.OrderRepository;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.service.dto.OrderItemRequest;
import com.example.smartfooddeliverysystem.service.exception.OrderValidationException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class OrderService {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final MenuItemRepository menuItemRepository;

    public OrderService(OrderRepository orderRepository,
                        RestaurantRepository restaurantRepository,
                        MenuItemRepository menuItemRepository) {
        this.orderRepository = orderRepository;
        this.restaurantRepository = restaurantRepository;
        this.menuItemRepository = menuItemRepository;
    }

    public Order placeOrder(Long customerId, Long restaurantId, String deliveryAddress,
                            double deliveryLat, double deliveryLng, List<OrderItemRequest> itemRequests) {

        if (customerId == null || customerId <= 0 || restaurantId == null || restaurantId <= 0) {
            throw new OrderValidationException("A customer and restaurant are required");
        }
        if (!Double.isFinite(deliveryLat) || !Double.isFinite(deliveryLng)
                || Math.abs(deliveryLat) > 90 || Math.abs(deliveryLng) > 180) {
            throw new OrderValidationException("Invalid delivery location");
        }

        // US2.2: Reject empty orders
        if (itemRequests == null || itemRequests.isEmpty()) {
            throw new OrderValidationException("Order must contain at least one item");
        }

        // Validate address
        if (deliveryAddress == null || deliveryAddress.isBlank() || deliveryAddress.trim().length() > 255) {
            throw new OrderValidationException("Invalid delivery address");
        }

        // Validate Restaurant existance and openness
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new OrderValidationException("Restaurant not found"));

        if (!restaurant.isOpen()) {
            throw new OrderValidationException("Restaurant is currently closed");
        }

        // US2.3: Enforce Delivery Zone Policy (Haversine formula)
        double distance = calculateDistanceKm(
                restaurant.getLatitude(), restaurant.getLongitude(),
                deliveryLat, deliveryLng
        );

        if (distance > restaurant.getDeliveryZoneRadiusKm()) {
            throw new OrderValidationException(
                    String.format("Delivery address is outside the delivery zone (Distance: %.2f km, Radius: %.2f km)",
                            distance, restaurant.getDeliveryZoneRadiusKm())
            );
        }

        BigDecimal calculatedTotal = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        for (OrderItemRequest request : itemRequests) {
            if (request == null || request.getMenuItemId() == null) {
                throw new OrderValidationException("Invalid menu item");
            }
            // US2.2: Reject invalid quantities
            if (request.getQuantity() <= 0) {
                throw new OrderValidationException("Item quantity must be greater than zero");
            }

            MenuItem menuItem = menuItemRepository.findById(request.getMenuItemId())
                    .orElseThrow(() -> new OrderValidationException("Menu item not found with ID: " + request.getMenuItemId()));

            // Ensure menu item belongs to the same restaurant
            if (!menuItem.getRestaurantId().equals(restaurantId)) {
                throw new OrderValidationException("All items in an order must belong to the specified restaurant");
            }

            // US2.2: Reject orders containing unavailable or inactive items
            if (!menuItem.isAvailable() || !menuItem.isActive()) {
                throw new OrderValidationException("Item '" + menuItem.getName() + "' is currently unavailable");
            }

            BigDecimal itemSubtotal = menuItem.getPrice().multiply(BigDecimal.valueOf(request.getQuantity()));
            calculatedTotal = calculatedTotal.add(itemSubtotal);

            orderItems.add(new OrderItem(
                    menuItem.getId(),
                    menuItem.getName(),
                    menuItem.getPrice(),
                    request.getQuantity()
            ));
        }

        // US2.3: Enforce Minimum Order Value
        if (calculatedTotal.compareTo(restaurant.getMinimumOrderValue()) < 0) {
            throw new OrderValidationException(
                    String.format("Order total ($%s) is below the minimum order value ($%s)",
                            calculatedTotal.toPlainString(), restaurant.getMinimumOrderValue().toPlainString())
            );
        }

        // US2.1: Place order with initial state PENDING
        Order newOrder = new Order(
                null,
                customerId,
                restaurantId,
                OrderStatus.PENDING,
                deliveryAddress,
                deliveryLat,
                deliveryLng,
                calculatedTotal,
                null,
                orderItems
        );

        return orderRepository.save(newOrder);
    }

    public void validateMinimumOrderValue(Long restaurantId, BigDecimal total) {
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new OrderValidationException("Restaurant not found"));
        if (total == null || total.compareTo(restaurant.getMinimumOrderValue()) < 0) {
            throw new OrderValidationException("Order less than minimum order value ($"
                    + restaurant.getMinimumOrderValue().toPlainString() + ").");
        }
    }

    public void cancelOrder(Long orderId, Long customerId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        if (!order.getCustomerId().equals(customerId)) {
            throw new IllegalStateException("You are not authorized to cancel this order");
        }

        // US2.4: Cancel an Order - Only PENDING orders can be cancelled
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new OrderValidationException("Cannot cancel order. Orders that have entered preparation or beyond cannot be cancelled.");
        }

        if (!orderRepository.updateStatusIfCurrent(orderId, OrderStatus.PENDING, OrderStatus.CANCELLED)) {
            throw new OrderValidationException("Order status has changed. Refresh your orders.");
        }
    }

    public List<Order> getManagerOrders(com.example.smartfooddeliverysystem.model.user.User manager, OrderStatus status) {
        Restaurant restaurant = requireManagerRestaurant(manager);
        if (status == null) throw new OrderValidationException("Choose an order status");
        return orderRepository.findByRestaurantId(restaurant.getId()).stream()
                .filter(order -> order.getStatus() == status)
                .sorted(java.util.Comparator.comparing(Order::getCreatedAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .collect(java.util.stream.Collectors.toList());
    }

    public void advanceManagerOrder(Long orderId, com.example.smartfooddeliverysystem.model.user.User manager,
                                    OrderStatus expectedStatus) {
        Restaurant restaurant = requireManagerRestaurant(manager);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderValidationException("Order not found"));
        if (!restaurant.getId().equals(order.getRestaurantId())) {
            throw new OrderValidationException("You cannot manage another restaurant's orders");
        }
        if (expectedStatus == null || order.getStatus() != expectedStatus) {
            throw new OrderValidationException("Order status has changed. Refresh your orders.");
        }
        if (!expectedStatus.hasManagerAction()) {
            throw new OrderValidationException("No restaurant action is available for this order");
        }
        if (!orderRepository.updateStatusForManager(orderId, manager.getId(), expectedStatus,
                expectedStatus.nextManagerStatus())) {
            throw new OrderValidationException("Order status or restaurant ownership has changed. Refresh your orders.");
        }
    }

    private Restaurant requireManagerRestaurant(com.example.smartfooddeliverysystem.model.user.User manager) {
        if (manager == null || manager.getId() == null
                || manager.getRole() != com.example.smartfooddeliverysystem.model.user.Role.MANAGER) {
            throw new OrderValidationException("Please log in as a restaurant manager");
        }
        return restaurantRepository.findByManagerId(manager.getId())
                .orElseThrow(() -> new OrderValidationException("No restaurant is linked to your account"));
    }

    public List<Order> getCustomerOrders(Long customerId) {
        return orderRepository.findByCustomerId(customerId);
    }

    public List<Order> getRestaurantOrders(Long restaurantId) {
        return orderRepository.findByRestaurantId(restaurantId);
    }

    private double calculateDistanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * c;
    }
}
