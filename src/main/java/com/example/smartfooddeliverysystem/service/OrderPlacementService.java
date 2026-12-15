package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.Cart;
import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.promotion.*;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.dto.OrderItemRequest;
import com.example.smartfooddeliverysystem.service.dto.OrderPlacementRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Objects;

public class OrderPlacementService {

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final MenuItemRepository menuItemRepository;
    private final OrderPricingService pricingService;

    private final PromotionService promotions;
    private final ApplicationTime time;
    private final SettingsRepository fulfillment;

    public OrderPlacementService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu) {
        this(orders, restaurants, menu, new SettingsRepository(),
                new PromotionService(new PromotionRepository(), restaurants, ApplicationTime.system()),
                ApplicationTime.system());
    }

    public OrderPlacementService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu,
                        DeliveryPricingStrategy pricing) {
        this(orders, restaurants, menu, Objects.requireNonNull(pricing), new SettingsRepository(),
                null, ApplicationTime.system());
    }

    public OrderPlacementService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu,
                        SettingsRepository settings, PromotionService promotions, ApplicationTime time) {
        this(orders, restaurants, menu, null, settings, Objects.requireNonNull(promotions), time);
    }

    private OrderPlacementService(OrderRepository orders, RestaurantRepository restaurants, MenuItemRepository menu,
                         DeliveryPricingStrategy pricing, SettingsRepository settings,
                         PromotionService promotions, ApplicationTime time) {
        this.orderRepository = orders;
        this.restaurantRepository = restaurants;
        this.menuItemRepository = menu;
        this.pricingService = new OrderPricingService(pricing,settings,promotions,time);
        this.promotions = promotions;
        this.fulfillment = Objects.requireNonNull(settings);
        this.time = Objects.requireNonNull(time);
    }

    public static List<OrderItemRequest> orderItems(Cart cart) {
        return cart.getItems().stream()
                .map(item -> new OrderItemRequest(item.getMenuItem().getId(), item.getQuantity()))
                .toList();
    }

    public synchronized void setDeliveryPricingStrategy(DeliveryPricingStrategy strategy) {
        pricingService.setDeliveryPricingStrategy(strategy);
    }

    public synchronized BigDecimal calculateDeliveryFee(double distance) {
        return pricingService.calculateDeliveryFee(distance);
    }

    public synchronized void setDiscountStrategy(DiscountStrategy strategy) {
        pricingService.setDiscountStrategy(strategy);
    }

    public synchronized BigDecimal calculateDiscount(BigDecimal subtotal, BigDecimal deliveryFee) {
        return pricingService.calculateDiscount(subtotal,deliveryFee);
    }

    public PricingSettings getPricingSettings() {
        return pricingService.getPricingSettings();
    }

    public Order placeOrder(Long customerId, Long restaurantId, String deliveryAddress,
                            double deliveryLat, double deliveryLng, List<OrderItemRequest> itemRequests) {
        return placeOrder(customerId, restaurantId, deliveryAddress, deliveryLat, deliveryLng, itemRequests,
                OrderType.STANDARD, null, null);
    }

    public Order placeOrder(Long customerId, Long restaurantId, String deliveryAddress,
                            double deliveryLat, double deliveryLng, List<OrderItemRequest> itemRequests,
                            OrderType type, String code,
                            OrderPriceBreakdown confirmedQuote) {
        Objects.requireNonNull(type, "Choose a delivery type");
        return placeOrder(customerId, new OrderPlacementRequest(
                restaurantId, deliveryAddress, deliveryLat, deliveryLng, itemRequests,
                deliveryType(type), null, code, confirmedQuote));
    }

    public Order placeOrder(Long customerId, OrderPlacementRequest request) {
        Objects.requireNonNull(request, "Order details are required");
        Long restaurantId = request.restaurantId();
        String deliveryAddress = request.deliveryAddress();
        double deliveryLat = request.latitude();
        double deliveryLng = request.longitude();
        List<OrderItemRequest> itemRequests = request.items();
        OrderType type = deliveryType(request.orderType());
        String promoCode = request.promoCode();
        OrderPriceBreakdown confirmedQuote = request.confirmedQuote();

        if (customerId == null || customerId <= 0 || restaurantId == null || restaurantId <= 0) {
            throw new IllegalArgumentException("A customer and restaurant are required");
        }
        if (deliveryAddress == null || deliveryAddress.isBlank() || deliveryAddress.trim().length() > 255) {
            throw new IllegalArgumentException("Invalid delivery address");
        }
        PricedOrder priced = priceOrder(restaurantId, deliveryLat, deliveryLng, itemRequests, type, promoCode);
        if (confirmedQuote != null && !priced.pricing().sameBill(confirmedQuote)) {
            throw new IllegalArgumentException("The price breakdown changed. Review the updated bill and place the order again.");
        }

        FulfillmentSettings scheduling = null;
        if (request.orderType() == OrderType.SCHEDULED) {
            scheduling = fulfillment.getFulfillment();
        }
        Instant release = releaseTime(request, scheduling);
        Instant confirmation = null;
        if (scheduling != null) {
            confirmation = request.scheduledFor().minusSeconds(scheduling.confirmationLeadMinutes() * 60L);
        }

        Order newOrder = Order.restore(null, customerId, restaurantId, OrderStatus.PENDING,
                deliveryAddress.trim(), deliveryLat, deliveryLng, priced.pricing(), null, priced.items(),
                null, request.orderType(), request.scheduledFor(), release, null, confirmation);
        newOrder.validatePlacement(time.now());
        try {
            return orderRepository.save(newOrder);
        } catch (ConcurrentModificationException error) {
            throw new IllegalArgumentException(error.getMessage(), error);
        }
    }

    public OrderPriceBreakdown quoteOrder(OrderPlacementRequest request) {
        FulfillmentSettings scheduling = null;
        if (request.orderType() == OrderType.SCHEDULED) {
            scheduling = fulfillment.getFulfillment();
        }
        releaseTime(request, scheduling);
        return priceOrder(request.restaurantId(), request.latitude(), request.longitude(), request.items(),
                deliveryType(request.orderType()), request.promoCode()).pricing();
    }

    private OrderType deliveryType(OrderType type) {
        Objects.requireNonNull(type, "Order type is required");
        return type == OrderType.EXPRESS ? OrderType.EXPRESS : OrderType.STANDARD;
    }

    public FulfillmentSettings getSchedulingSettings() {
        return fulfillment.getFulfillment();
    }

    public ApplicationTime getTime() {
        return time;
    }

    private Instant releaseTime(OrderPlacementRequest request,
                                FulfillmentSettings settings) {
        if (request.orderType() != OrderType.SCHEDULED) {
            return null;
        }

        Objects.requireNonNull(settings, "Scheduling settings are required");

        Instant now = time.now();
        Instant release = request.scheduledFor()
                .minusSeconds(settings.preparationLeadMinutes() * 60L);

        if (!request.scheduledFor().isAfter(now) || release.isBefore(now)) {
            throw new IllegalArgumentException("Choose a future delivery time with enough preparation notice");
        }
        return release;
    }

    public Instant resolveScheduledTime(LocalDateTime local) {
        Objects.requireNonNull(local, "Scheduled delivery time is required");
        var offsets = time.zone().getRules().getValidOffsets(local);
        if (offsets.size() != 1) {
            throw new IllegalArgumentException("This local time is ambiguous or unavailable because of a clock change. Choose another time.");
        }
        return local.toInstant(offsets.get(0));
    }

    public OrderPriceBreakdown quoteOrder(Long restaurantId, double deliveryLat, double deliveryLng,
                                         List<OrderItemRequest> itemRequests) {
        return quoteOrder(restaurantId, deliveryLat, deliveryLng, itemRequests, OrderType.STANDARD, null);
    }

    public OrderPriceBreakdown quoteOrder(Long restaurantId, double latitude, double longitude,
                                         List<OrderItemRequest> items, OrderType type, String code) {
        return priceOrder(restaurantId, latitude, longitude, items, type, code).pricing();
    }

    private record PricedOrder(OrderPriceBreakdown pricing, List<OrderItem> items) { }

    private PricedOrder priceOrder(Long restaurantId, double deliveryLat, double deliveryLng,
                                  List<OrderItemRequest> itemRequests,
                                  OrderType type, String code) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new IllegalArgumentException("A restaurant is required");
        }
        if (!Double.isFinite(deliveryLat) || !Double.isFinite(deliveryLng)
                || Math.abs(deliveryLat) > 90 || Math.abs(deliveryLng) > 180) {
            throw new IllegalArgumentException("Invalid delivery location");
        }

        if (itemRequests == null || itemRequests.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));

        if (restaurant.getStatus() != RestaurantStatus.APPROVED) {
            throw new IllegalArgumentException("Restaurant is not approved to accept orders");
        }
        if (!restaurant.isOpen()) {
            throw new IllegalArgumentException("Restaurant is currently closed");
        }

        double distance = calculateDistanceKm(
                restaurant.getLatitude(), restaurant.getLongitude(),
                deliveryLat, deliveryLng
        );

        if (distance > restaurant.getDeliveryZoneRadiusKm()) {
            throw new IllegalArgumentException(
                    String.format("Delivery address is outside the delivery zone (Distance: %.2f km, Radius: %.2f km)",
                            distance, restaurant.getDeliveryZoneRadiusKm())
            );
        }

        BigDecimal calculatedTotal = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        long totalUnits = 0;
        for (OrderItemRequest request : itemRequests) {
            if (request == null || request.getMenuItemId() == null) {
                throw new IllegalArgumentException("Invalid menu item");
            }

            if (request.getQuantity() <= 0) {
                throw new IllegalArgumentException("Item quantity must be greater than zero");
            }

            totalUnits += request.getQuantity();
            if (totalUnits > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("The combined item quantity is too large");
            }

            MenuItem menuItem = menuItemRepository.findById(request.getMenuItemId())
                    .orElseThrow(() -> new IllegalArgumentException("Menu item not found with ID: " + request.getMenuItemId()));

            if (!menuItem.getRestaurantId().equals(restaurantId)) {
                throw new IllegalArgumentException("All items in an order must belong to the specified restaurant");
            }

            if (!menuItem.isAvailable() || !menuItem.isActive()) {
                throw new IllegalArgumentException("Item '" + menuItem.getName() + "' is currently unavailable");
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
            throw new IllegalArgumentException(
                    String.format("Order total ($%s) is below the minimum order value ($%s)",
                            calculatedTotal.toPlainString(), restaurant.getMinimumOrderValue().toPlainString())
            );
        }

        OrderPriceBreakdown bill = promotions == null
                ? new OrderPriceBreakdown(calculatedTotal, calculateDeliveryFee(distance), distance)
                : price(restaurantId, calculatedTotal, distance, type, code);
        boolean hasPromoCode = code != null && !code.isBlank();
        if (promotions == null && (type != OrderType.STANDARD || hasPromoCode)) {
            throw new IllegalArgumentException("Promotions and Express require configurable pricing");
        }
        return new PricedOrder(bill, List.copyOf(orderItems));
    }

    private double calculateDistanceKm(double lat1, double lon1, double lat2, double lon2) {
        return GeoDistance.kilometers(lat1, lon1, lat2, lon2);
    }

    public synchronized OrderPriceBreakdown price(Long restaurantId, BigDecimal subtotal, double distance,
                                                  OrderType type, String promoCode) {
        return pricingService.price(restaurantId,subtotal,distance,type,promoCode);
    }
}
