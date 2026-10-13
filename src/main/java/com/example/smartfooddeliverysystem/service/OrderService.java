package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.OrderItem;
import com.example.smartfooddeliverysystem.model.order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryPricingStrategy;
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


    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final MenuItemRepository menuItemRepository;
    private final DeliveryPricingStrategy deliveryPricing;
    private final OrderPricingService orderPricing;

    public OrderService(OrderRepository orderRepository,
                        RestaurantRepository restaurantRepository,
                        MenuItemRepository menuItemRepository) {
        this(orderRepository, restaurantRepository, menuItemRepository,
                new OrderPricingService(new com.example.smartfooddeliverysystem.repository.PricingSettingsRepositoryPostgres(),
                    new PromotionService(new com.example.smartfooddeliverysystem.repository.PromotionRepositoryPostgres(),restaurantRepository,ApplicationTime.system()),ApplicationTime.system()));
    }

    public OrderService(OrderRepository orderRepository, RestaurantRepository restaurantRepository,
                        MenuItemRepository menuItemRepository, DeliveryPricingStrategy deliveryPricing) {
        this.orderRepository = orderRepository;
        this.restaurantRepository = restaurantRepository;
        this.menuItemRepository = menuItemRepository;
        this.deliveryPricing = java.util.Objects.requireNonNull(deliveryPricing);
        this.orderPricing = null;
    }

    public OrderService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu,
                        OrderPricingService pricing) {
        this.orderRepository=orders;this.restaurantRepository=restaurants;this.menuItemRepository=menu;
        this.orderPricing=java.util.Objects.requireNonNull(pricing);this.deliveryPricing=null;
    }

    public com.example.smartfooddeliverysystem.model.delivery.PricingSettings getPricingSettings() {
        if(orderPricing==null) throw new IllegalStateException("Configurable pricing is not configured");
        return orderPricing.settings();
    }

    public Order placeOrder(Long customerId, Long restaurantId, String deliveryAddress,
                            double deliveryLat, double deliveryLng, List<OrderItemRequest> itemRequests) {
        return placeOrder(customerId,restaurantId,deliveryAddress,deliveryLat,deliveryLng,itemRequests,
                com.example.smartfooddeliverysystem.model.delivery.DeliveryType.STANDARD,null,null);
    }

    public Order placeOrder(Long customerId, Long restaurantId, String deliveryAddress,
                            double deliveryLat, double deliveryLng, List<OrderItemRequest> itemRequests,
                            com.example.smartfooddeliverysystem.model.delivery.DeliveryType type,String code,
                            OrderPriceBreakdown confirmedQuote) {

        if (customerId == null || customerId <= 0 || restaurantId == null || restaurantId <= 0) {
            throw new OrderValidationException("A customer and restaurant are required");
        }
        if (deliveryAddress == null || deliveryAddress.isBlank() || deliveryAddress.trim().length() > 255) {
            throw new OrderValidationException("Invalid delivery address");
        }
        PricedOrder priced = priceOrder(restaurantId, deliveryLat, deliveryLng, itemRequests,type,code);
        if(confirmedQuote!=null && !priced.pricing().sameBill(confirmedQuote))
            throw new com.example.smartfooddeliverysystem.service.exception.PriceChangedException();
        Order newOrder = new Order(null, customerId, restaurantId, OrderStatus.PENDING,
                deliveryAddress.trim(), deliveryLat, deliveryLng, priced.pricing(), null, priced.items(), null);

        if (priced.pricing().deliveryType() == com.example.smartfooddeliverysystem.model.delivery.DeliveryType.EXPRESS) {
            newOrder = new com.example.smartfooddeliverysystem.model.order.ExpressOrder(
                    null, customerId, restaurantId, OrderStatus.PENDING,
                    deliveryAddress.trim(), deliveryLat, deliveryLng, priced.pricing(), null, priced.items(), null
            );
        } else {
            newOrder = new Order(null, customerId, restaurantId, OrderStatus.PENDING,
                    deliveryAddress.trim(), deliveryLat, deliveryLng, priced.pricing(), null, priced.items(), null);
        }

        return orderRepository.save(newOrder);
    }


    public OrderPriceBreakdown quoteOrder(Long restaurantId, double deliveryLat, double deliveryLng,
                                         List<OrderItemRequest> itemRequests) {
        return quoteOrder(restaurantId,deliveryLat,deliveryLng,itemRequests,
                com.example.smartfooddeliverysystem.model.delivery.DeliveryType.STANDARD,null);
    }

    public OrderPriceBreakdown quoteOrder(Long restaurantId,double lat,double lng,List<OrderItemRequest> items,
            com.example.smartfooddeliverysystem.model.delivery.DeliveryType type,String code) {
        return priceOrder(restaurantId,lat,lng,items,type,code).pricing();
    }

    private record PricedOrder(OrderPriceBreakdown pricing, List<OrderItem> items) { }

    private PricedOrder priceOrder(Long restaurantId, double deliveryLat, double deliveryLng,
                                  List<OrderItemRequest> itemRequests,
                                  com.example.smartfooddeliverysystem.model.delivery.DeliveryType type,String code) {
        if (restaurantId == null || restaurantId <= 0) throw new OrderValidationException("A restaurant is required");
        if (!Double.isFinite(deliveryLat) || !Double.isFinite(deliveryLng)
                || Math.abs(deliveryLat) > 90 || Math.abs(deliveryLng) > 180) {
            throw new OrderValidationException("Invalid delivery location");
        }


        if (itemRequests == null || itemRequests.isEmpty()) {
            throw new OrderValidationException("Order must contain at least one item");
        }


        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new OrderValidationException("Restaurant not found"));

        if (!restaurant.isOpen()) {
            throw new OrderValidationException("Restaurant is currently closed");
        }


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

            if (request.getQuantity() <= 0) {
                throw new OrderValidationException("Item quantity must be greater than zero");
            }

            MenuItem menuItem = menuItemRepository.findById(request.getMenuItemId())
                    .orElseThrow(() -> new OrderValidationException("Menu item not found with ID: " + request.getMenuItemId()));

            if (!menuItem.getRestaurantId().equals(restaurantId)) {
                throw new OrderValidationException("All items in an order must belong to the specified restaurant");
            }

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

        if (calculatedTotal.compareTo(restaurant.getMinimumOrderValue()) < 0) {
            throw new OrderValidationException(
                    String.format("Order total ($%s) is below the minimum order value ($%s)",
                            calculatedTotal.toPlainString(), restaurant.getMinimumOrderValue().toPlainString())
            );
        }

        OrderPriceBreakdown bill=orderPricing==null
                ? new OrderPriceBreakdown(calculatedTotal,deliveryPricing.calculateFee(distance),distance)
                : orderPricing.price(restaurantId,calculatedTotal,distance,type,code);
        if(orderPricing==null && (type!=com.example.smartfooddeliverysystem.model.delivery.DeliveryType.STANDARD || (code!=null && !code.isBlank())))
            throw new OrderValidationException("Promotions and Express require configurable pricing");
        return new PricedOrder(bill,List.copyOf(orderItems));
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
        if (manager == null || manager.getId() == null || !manager.isActive()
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
        return com.example.smartfooddeliverysystem.model.delivery.GeoDistance.kilometers(lat1,lon1,lat2,lon2);
    }
}
