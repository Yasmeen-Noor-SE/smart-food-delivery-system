package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.Cart;
import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.promotion.*;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.dto.OrderItemRequest;
import com.example.smartfooddeliverysystem.service.dto.OrderPlacementRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class OrderService {

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final OrderPlacementService placement;

    private final ApplicationTime time;
    private final SettingsRepository fulfillment;

    public OrderService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu) {
        this(orders, restaurants, menu, new SettingsRepository(),
                new PromotionService(new PromotionRepository(), restaurants, ApplicationTime.system()),
                ApplicationTime.system());
    }

    public OrderService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu,
                        DeliveryPricingStrategy pricing) {
        this(orders, restaurants, menu, Objects.requireNonNull(pricing), new SettingsRepository(),
                null, ApplicationTime.system());
    }

    public OrderService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu,
                        SettingsRepository settings, PromotionService promotions, ApplicationTime time) {
        this(orders, restaurants, menu, null, settings, Objects.requireNonNull(promotions), time);
    }

    private OrderService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu,
                         DeliveryPricingStrategy pricing, SettingsRepository settings,
                         PromotionService promotions, ApplicationTime time) {
        this.orderRepository = orders;
        this.restaurantRepository = restaurants;
        this.placement = pricing == null ? new OrderPlacementService(orders,restaurants,menu,settings,promotions,time) : new OrderPlacementService(orders,restaurants,menu,pricing);
        this.fulfillment = Objects.requireNonNull(settings);
        this.time = Objects.requireNonNull(time);
    }

    public static List<OrderItemRequest> orderItems(Cart cart) {
        return OrderPlacementService.orderItems(cart);
    }

    public synchronized void setDeliveryPricingStrategy(DeliveryPricingStrategy strategy) {
        placement.setDeliveryPricingStrategy(strategy);
    }

    public synchronized BigDecimal calculateDeliveryFee(double distance) {
        return placement.calculateDeliveryFee(distance);
    }

    public synchronized void setDiscountStrategy(DiscountStrategy strategy) {
        placement.setDiscountStrategy(strategy);
    }

    public synchronized BigDecimal calculateDiscount(BigDecimal subtotal, BigDecimal deliveryFee) {
        return placement.calculateDiscount(subtotal,deliveryFee);
    }

    public PricingSettings getPricingSettings() {
        return placement.getPricingSettings();
    }

    public Order placeOrder(Long customerId, Long restaurantId, String deliveryAddress,
                            double deliveryLat, double deliveryLng, List<OrderItemRequest> itemRequests) {
        return placement.placeOrder(customerId,restaurantId,deliveryAddress,deliveryLat,deliveryLng,itemRequests);
    }

    public Order placeOrder(Long customerId, Long restaurantId, String deliveryAddress,
                            double deliveryLat, double deliveryLng, List<OrderItemRequest> itemRequests,
                            OrderType type, String code,
                            OrderPriceBreakdown confirmedQuote) {
        return placement.placeOrder(customerId,restaurantId,deliveryAddress,deliveryLat,deliveryLng,itemRequests,type,code,confirmedQuote);
    }

    public Order placeOrder(Long customerId, OrderPlacementRequest request) {
        return placement.placeOrder(customerId,request);
    }

    public OrderPriceBreakdown quoteOrder(OrderPlacementRequest request) {
        return placement.quoteOrder(request);
    }

    public FulfillmentSettings getSchedulingSettings() {
        return fulfillment.getFulfillment();
    }

    public ApplicationTime getTime() {
        return time;
    }

    public Instant resolveScheduledTime(LocalDateTime local) {
        return placement.resolveScheduledTime(local);
    }

    public List<Order> getUpcomingManagerOrders(User manager) {
        Restaurant restaurant = requireManagerRestaurant(manager);
        Instant now = time.now();
        return orderRepository.findByRestaurantId(restaurant.getId()).stream()
                .filter(order -> order.getType() == OrderType.SCHEDULED)
                .filter(order -> !order.getStatus().isTerminal())
                .filter(order -> !order.isReleased(now))
                .sorted(Comparator.comparing(Order::getPreparationReleaseAt))
                .toList();
    }

    public OrderPriceBreakdown quoteOrder(Long restaurantId, double deliveryLat, double deliveryLng,
                                         List<OrderItemRequest> itemRequests) {
        return placement.quoteOrder(restaurantId,deliveryLat,deliveryLng,itemRequests);
    }

    public OrderPriceBreakdown quoteOrder(Long restaurantId, double latitude, double longitude,
                                         List<OrderItemRequest> items, OrderType type, String code) {
        return placement.quoteOrder(restaurantId,latitude,longitude,items,type,code);
    }

    public void validateMinimumOrderValue(Long restaurantId, BigDecimal total) {
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));
        if (total == null || total.compareTo(restaurant.getMinimumOrderValue()) < 0) {
            throw new IllegalArgumentException("Order less than minimum order value ($"
                    + restaurant.getMinimumOrderValue().toPlainString() + ").");
        }
    }

    public void cancelOrder(Long orderId, Long customerId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        if (!order.getCustomerId().equals(customerId)) {
            throw new IllegalStateException("You are not authorized to cancel this order");
        }

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalArgumentException("Only Pending orders can be cancelled. This order has already been confirmed or processed.");
        }

        try {
            if (!orderRepository.updateStatusIfCurrent(orderId, OrderStatus.PENDING, OrderStatus.CANCELLED)) {
                throw new IllegalArgumentException("Order status has changed. Refresh your orders.");
            }
        } catch (ConcurrentModificationException error) {
            throw new IllegalArgumentException(error.getMessage(), error);
        }
    }

    public List<Order> getManagerOrders(User manager, OrderStatus status) {
        Restaurant restaurant = requireManagerRestaurant(manager);
        if (status == null) {
            throw new IllegalArgumentException("Choose an order status");
        }
        return orderRepository.findByRestaurantId(restaurant.getId()).stream()
                .filter(order -> order.getStatus() == status)
                .filter(this::isVisibleToManager)
                .sorted(Comparator.comparing(Order::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
    }

    private boolean isVisibleToManager(Order order) {
        if (order.getStatus().isTerminal() || order.getType() != OrderType.SCHEDULED) {
            return true;
        }
        if (order.getStatus() == OrderStatus.PENDING) {
            return order.isConfirmationOpen(time.now());
        }
        return order.isReleased(time.now());
    }

    public void advanceManagerOrder(Long orderId, User manager,
                                    OrderStatus expectedStatus) {
        Restaurant restaurant = requireManagerRestaurant(manager);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!restaurant.getId().equals(order.getRestaurantId())) {
            throw new IllegalArgumentException("You cannot manage another restaurant's orders");
        }
        if (expectedStatus == null || order.getStatus() != expectedStatus) {
            throw new IllegalArgumentException("Order status has changed. Refresh your orders.");
        }
        if (!expectedStatus.hasManagerAction()) {
            throw new IllegalArgumentException("No restaurant action is available for this order");
        }
        if (!order.isManagerActionOpen(time.now())) {
            String message = expectedStatus == OrderStatus.PENDING
                    ? "Confirmation has not opened for this Scheduled order yet"
                    : "This Scheduled order is not ready for preparation yet";
            throw new IllegalArgumentException(message);
        }
        if (!orderRepository.updateStatusForManager(orderId, manager.getId(), expectedStatus,
                expectedStatus.nextManagerStatus())) {
            throw new IllegalArgumentException("Order status or restaurant ownership has changed. Refresh your orders.");
        }
    }

    private Restaurant requireManagerRestaurant(User manager) {
        if (manager == null || manager.getId() == null || !manager.isActive()
                || manager.getRole() != Role.MANAGER) {
            throw new IllegalArgumentException("Please log in as a restaurant manager");
        }
        Restaurant restaurant = restaurantRepository.findByManagerId(manager.getId())
                .orElseThrow(() -> new IllegalArgumentException("No restaurant is linked to your account"));
        if (restaurant.getStatus() != RestaurantStatus.APPROVED) {
            throw new IllegalArgumentException("Your restaurant must be approved before managing orders.");
        }
        return restaurant;
    }

    public List<Order> getCustomerOrders(Long customerId) {
        return orderRepository.findByCustomerId(customerId);
    }

    public List<Order> getRestaurantOrders(Long restaurantId) {
        return orderRepository.findByRestaurantId(restaurantId);
    }

    public synchronized OrderPriceBreakdown price(Long restaurantId, BigDecimal subtotal, double distance,
                                                  OrderType type, String promoCode) {
        return placement.price(restaurantId,subtotal,distance,type,promoCode);
    }
}
