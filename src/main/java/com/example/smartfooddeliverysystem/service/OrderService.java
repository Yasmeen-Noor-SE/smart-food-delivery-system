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
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.dto.OrderItemRequest;
import com.example.smartfooddeliverysystem.service.dto.OrderPlacementRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class OrderService {

    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurantRepository;
    private final MenuItemRepository menuItemRepository;
    private DeliveryPricingStrategy deliveryPricing;
    private DiscountStrategy discountStrategy;
    private final PromotionService promotions;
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
        this.menuItemRepository = menu;
        this.deliveryPricing = pricing;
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
        deliveryPricing = Objects.requireNonNull(strategy, "Delivery pricing strategy is required");
    }

    public synchronized BigDecimal calculateDeliveryFee(double distance) {
        if (deliveryPricing == null) {
            throw new IllegalStateException("Delivery pricing strategy is not configured");
        }
        return deliveryPricing.calculateFee(distance);
    }

    public synchronized void setDiscountStrategy(DiscountStrategy strategy) {
        discountStrategy = Objects.requireNonNull(strategy, "Discount strategy is required");
    }

    public synchronized BigDecimal calculateDiscount(BigDecimal subtotal, BigDecimal deliveryFee) {
        if (discountStrategy == null) {
            throw new IllegalStateException("Discount strategy is not configured");
        }
        return discountStrategy.calculateDiscount(subtotal, deliveryFee);
    }

    public PricingSettings getPricingSettings() {
        if (promotions == null) {
            throw new IllegalStateException("Configurable pricing is not configured");
        }
        return fulfillment.getPricing();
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

    private Instant releaseTime(OrderPlacementRequest request, FulfillmentSettings settings) {
        if (request.orderType() != OrderType.SCHEDULED) {
            return null;
        }
        Instant now = time.now();
        Instant release = request.scheduledFor().minusSeconds(settings.preparationLeadMinutes() * 60L);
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

    private double calculateDistanceKm(double lat1, double lon1, double lat2, double lon2) {
        return GeoDistance.kilometers(lat1, lon1, lat2, lon2);
    }

    public synchronized OrderPriceBreakdown price(Long restaurantId, BigDecimal subtotal, double distance,
                                                  OrderType type, String promoCode) {
        DeliveryPricingStrategy previousPricing = deliveryPricing;
        DiscountStrategy previousDiscount = discountStrategy;
        try {
            PricingSettings settings = getPricingSettings();
            Objects.requireNonNull(type, "Choose a delivery type");
            if (type == OrderType.EXPRESS && !settings.expressEnabled()) {
                throw new IllegalArgumentException("Express delivery is currently disabled. Choose Standard.");
            }

            DeliveryPricingStrategy distancePricing = new DistanceBasedDeliveryPricing(
                    settings.baseFee(), settings.ratePerKm());
            setDeliveryPricingStrategy(distancePricing);
            BigDecimal baseDeliveryFee = calculateDeliveryFee(distance);

            DeliveryPricingStrategy peakPricing = new PeakHourDeliveryPricing(
                    settings, distancePricing, time.now().atZone(time.zone()).toLocalTime());
            setDeliveryPricingStrategy(peakPricing);
            BigDecimal standardDeliveryFee = calculateDeliveryFee(distance);

            if (type == OrderType.EXPRESS) {
                setDeliveryPricingStrategy(new ExpressDeliveryPricing(peakPricing, settings.expressSurcharge()));
            }
            BigDecimal finalDeliveryFee = calculateDeliveryFee(distance);
            BigDecimal peakSurcharge = standardDeliveryFee.subtract(baseDeliveryFee);
            BigDecimal expressSurcharge = finalDeliveryFee.subtract(standardDeliveryFee);

            setDiscountStrategy(new FreeDeliveryDiscountStrategy(settings));
            BigDecimal freeDeliverySaving = calculateDiscount(subtotal, baseDeliveryFee);

            BigDecimal foodDiscount = BigDecimal.ZERO;
            String appliedCode = null;
            Promotion promotion = null;
            if (promoCode != null && !promoCode.isBlank()) {
                promotion = promotions.redeem(promoCode, restaurantId, subtotal);
                setDiscountStrategy(new PercentageDiscountStrategy(promotion));
                foodDiscount = calculateDiscount(subtotal, baseDeliveryFee);
                appliedCode = promotion.code();
            }

            BigDecimal freeDeliveryThreshold = settings.freeDeliveryEnabled()
                    ? settings.freeDeliveryThreshold() : null;
            OrderPriceBreakdown.PricingRevision revision = new OrderPriceBreakdown.PricingRevision(
                    settings.version(),
                    promotion == null ? null : promotion.id(),
                    promotion == null ? null : promotion.version());

            return new OrderPriceBreakdown(subtotal, baseDeliveryFee, distance, foodDiscount,
                    freeDeliverySaving, peakSurcharge, expressSurcharge, type, appliedCode,
                    settings.expressEnabled(), freeDeliveryThreshold, revision);
        } finally {
            deliveryPricing = previousPricing;
            discountStrategy = previousDiscount;
        }
    }
}
