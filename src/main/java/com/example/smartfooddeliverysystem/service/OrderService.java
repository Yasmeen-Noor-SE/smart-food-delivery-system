package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.dto.OrderPlacementRequest;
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
    private final ApplicationTime time;
    private final FulfillmentSettingsRepository fulfillment;

    public OrderService(OrderRepository orders,RestaurantRepository restaurants,MenuItemRepository menu){
        this(orders,restaurants,menu,new OrderPricingService(new PricingSettingsRepositoryPostgres(),
            new PromotionService(new PromotionRepositoryPostgres(),restaurants,ApplicationTime.system()),ApplicationTime.system()));
    }
    public OrderService(OrderRepository orders,RestaurantRepository restaurants,MenuItemRepository menu,DeliveryPricingStrategy pricing){
        this(orders,restaurants,menu,java.util.Objects.requireNonNull(pricing),null,new FulfillmentSettingsRepositoryPostgres(),ApplicationTime.system());
    }
    public OrderService(OrderRepository orders,RestaurantRepository restaurants,MenuItemRepository menu,OrderPricingService pricing){
        this(orders,restaurants,menu,null,java.util.Objects.requireNonNull(pricing),new FulfillmentSettingsRepositoryPostgres(),ApplicationTime.system());
    }
    private OrderService(OrderRepository orders,RestaurantRepository restaurants,MenuItemRepository menu,DeliveryPricingStrategy legacyPricing,OrderPricingService pricing,
            FulfillmentSettingsRepository fulfillment,ApplicationTime time){
        this.orderRepository=orders;this.restaurantRepository=restaurants;this.menuItemRepository=menu;
        this.deliveryPricing=legacyPricing;this.orderPricing=pricing;this.fulfillment=java.util.Objects.requireNonNull(fulfillment);this.time=java.util.Objects.requireNonNull(time);
    }

    public com.example.smartfooddeliverysystem.model.delivery.PricingSettings getPricingSettings() {
        if(orderPricing==null) throw new IllegalStateException("Configurable pricing is not configured");
        return orderPricing.settings();
    }

    public OrderService(OrderRepository orders,RestaurantRepository restaurants,MenuItemRepository menu,OrderPricingService pricing,
            FulfillmentSettingsRepository fulfillment,ApplicationTime time){
        this(orders,restaurants,menu,null,java.util.Objects.requireNonNull(pricing),fulfillment,time);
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
        java.util.Objects.requireNonNull(type,"Choose a delivery type");
        return placeOrder(customerId,new OrderPlacementRequest(restaurantId,deliveryAddress,deliveryLat,deliveryLng,itemRequests,
                type==com.example.smartfooddeliverysystem.model.delivery.DeliveryType.EXPRESS?OrderType.EXPRESS:OrderType.STANDARD,
                null,code,confirmedQuote));
    }

    public Order placeOrder(Long customerId,OrderPlacementRequest request){
        java.util.Objects.requireNonNull(request,"Order details are required");
        Long restaurantId=request.restaurantId();String deliveryAddress=request.deliveryAddress();
        double deliveryLat=request.latitude(),deliveryLng=request.longitude();var itemRequests=request.items();
        var type=deliveryType(request.orderType());String code=request.promoCode();OrderPriceBreakdown confirmedQuote=request.confirmedQuote();

        if (customerId == null || customerId <= 0 || restaurantId == null || restaurantId <= 0) {
            throw new OrderValidationException("A customer and restaurant are required");
        }
        if (deliveryAddress == null || deliveryAddress.isBlank() || deliveryAddress.trim().length() > 255) {
            throw new OrderValidationException("Invalid delivery address");
        }
        PricedOrder priced = priceOrder(restaurantId, deliveryLat, deliveryLng, itemRequests,type,code);
        if(confirmedQuote!=null && !priced.pricing().sameBill(confirmedQuote))
            throw new com.example.smartfooddeliverysystem.service.exception.PriceChangedException();
        FulfillmentSettings scheduling = request.orderType() == OrderType.SCHEDULED ? fulfillment.get() : null;
        java.time.Instant release=releaseTime(request,scheduling);
        java.time.Instant confirmation=scheduling == null ? null : request.scheduledFor().minusSeconds(scheduling.confirmationLeadMinutes()*60L);
        Order newOrder=OrderFactory.restore(null,customerId,restaurantId,OrderStatus.PENDING,
                deliveryAddress.trim(),deliveryLat,deliveryLng,priced.pricing(),null,priced.items(),null,request.orderType(),request.scheduledFor(),release,null,confirmation);
        try{newOrder.validatePlacement(time.now());}catch(IllegalArgumentException e){throw new OrderValidationException(e.getMessage());}
        try { return orderRepository.save(newOrder); }
        catch (com.example.smartfooddeliverysystem.repository.exception.OrderPlacementConflictException error) {
            throw new OrderValidationException(error.getMessage());
        }
    }

    public OrderPriceBreakdown quoteOrder(OrderPlacementRequest request){
        releaseTime(request,request.orderType()==OrderType.SCHEDULED ? fulfillment.get() : null);
        return priceOrder(request.restaurantId(),request.latitude(),request.longitude(),request.items(),deliveryType(request.orderType()),request.promoCode()).pricing();
    }
    private com.example.smartfooddeliverysystem.model.delivery.DeliveryType deliveryType(OrderType type){
        java.util.Objects.requireNonNull(type,"Order type is required");
        return type==OrderType.EXPRESS?com.example.smartfooddeliverysystem.model.delivery.DeliveryType.EXPRESS:com.example.smartfooddeliverysystem.model.delivery.DeliveryType.STANDARD;
    }
    public FulfillmentSettings getSchedulingSettings() { return fulfillment.get(); }
    public ApplicationTime getTime() { return time; }
    private java.time.Instant releaseTime(OrderPlacementRequest request,FulfillmentSettings settings){
        if(request.orderType()!=OrderType.SCHEDULED)return null;
        java.time.Instant now=time.now();
        java.time.Instant release=request.scheduledFor().minusSeconds(settings.preparationLeadMinutes()*60L);
        if(!request.scheduledFor().isAfter(now) || release.isBefore(now))throw new OrderValidationException("Choose a future delivery time with enough preparation notice");
        return release;
    }
    public java.time.Instant resolveScheduledTime(java.time.LocalDateTime local){
        java.util.Objects.requireNonNull(local,"Scheduled delivery time is required");
        var offsets=time.zone().getRules().getValidOffsets(local);
        if(offsets.size()!=1)throw new OrderValidationException("This local time is ambiguous or unavailable because of a clock change. Choose another time.");
        return local.toInstant(offsets.get(0));
    }
    public List<Order> getUpcomingManagerOrders(com.example.smartfooddeliverysystem.model.user.User manager){
        var restaurant=requireManagerRestaurant(manager);var now=time.now();
        return orderRepository.findByRestaurantId(restaurant.getId()).stream().filter(o->o.getType()==OrderType.SCHEDULED && !o.getStatus().isTerminal() && !o.isReleased(now))
                .sorted(java.util.Comparator.comparing(Order::getPreparationReleaseAt)).toList();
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

        if (restaurant.getStatus() != com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus.APPROVED)
            throw new OrderValidationException("Restaurant is not approved to accept orders");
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

        long totalUnits = 0;
        for (OrderItemRequest request : itemRequests) {
            if (request == null || request.getMenuItemId() == null) {
                throw new OrderValidationException("Invalid menu item");
            }

            if (request.getQuantity() <= 0) {
                throw new OrderValidationException("Item quantity must be greater than zero");
            }

            totalUnits += request.getQuantity();
            if (totalUnits > Integer.MAX_VALUE) throw new OrderValidationException("The combined item quantity is too large");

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

        try {
            OrderPriceBreakdown bill=orderPricing==null
                    ? new OrderPriceBreakdown(calculatedTotal,deliveryPricing.calculateFee(distance),distance)
                    : orderPricing.price(restaurantId,calculatedTotal,distance,type,code);
            if(orderPricing==null && (type!=com.example.smartfooddeliverysystem.model.delivery.DeliveryType.STANDARD || (code!=null && !code.isBlank())))
                throw new OrderValidationException("Promotions and Express require configurable pricing");
            return new PricedOrder(bill,List.copyOf(orderItems));
        } catch (IllegalArgumentException error) {
            throw new OrderValidationException(error.getMessage());
        }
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
            throw new OrderValidationException("Only Pending orders can be cancelled. This order has already been confirmed or processed.");
        }

        try {
            if (!orderRepository.updateStatusIfCurrent(orderId, OrderStatus.PENDING, OrderStatus.CANCELLED))
                throw new OrderValidationException("Order status has changed. Refresh your orders.");
        } catch(com.example.smartfooddeliverysystem.repository.exception.PaymentConflictException error) {
            throw new OrderValidationException(error.getMessage());
        }
    }

    public List<Order> getManagerOrders(com.example.smartfooddeliverysystem.model.user.User manager, OrderStatus status) {
        Restaurant restaurant = requireManagerRestaurant(manager);
        if (status == null) throw new OrderValidationException("Choose an order status");
        return orderRepository.findByRestaurantId(restaurant.getId()).stream()
                .filter(order -> order.getStatus() == status)
                .filter(order -> order.getStatus().isTerminal() || order.getType()!=OrderType.SCHEDULED || (status==OrderStatus.PENDING ? order.isConfirmationOpen(time.now()) : order.isReleased(time.now())))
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
        if(!order.isManagerActionOpen(time.now()))throw new OrderValidationException(expectedStatus==OrderStatus.PENDING ? "Confirmation has not opened for this Scheduled order yet" : "This Scheduled order is not ready for preparation yet");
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
        Restaurant restaurant = restaurantRepository.findByManagerId(manager.getId())
                .orElseThrow(() -> new OrderValidationException("No restaurant is linked to your account"));
        if (restaurant.getStatus() != com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus.APPROVED)
            throw new OrderValidationException("Your restaurant must be approved before managing orders.");
        return restaurant;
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
