package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.delivery.AssignmentStrategyType;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.dto.*;
import com.example.smartfooddeliverysystem.service.exception.*;
import java.util.*;
import java.util.logging.*;

public class DeliveryWorkflowService {
    private static final Logger LOG=Logger.getLogger(DeliveryWorkflowService.class.getName());
    private final DriverService drivers;
    private final DriverRepository driverRepository;
    private final OrderService orders;
    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurants;
    private final DeliveryWorkflowRepository workflow;
    private final DeliverySettingsRepository settings;
    private final DeliveryDispatchService dispatch;
    private final PaymentService payments;
    public DeliveryWorkflowService(DriverService drivers, DriverRepository driverRepository, OrderService orders,
            OrderRepository orderRepository, RestaurantRepository restaurants, DeliveryWorkflowRepository workflow,
            DeliverySettingsRepository settings, DeliveryDispatchService dispatch) {
        this(drivers,driverRepository,orders,orderRepository,restaurants,workflow,settings,dispatch,
            new PaymentService(new PaymentRepositoryPostgres(),orderRepository,restaurants,ApplicationTime.system()));
    }
    public DeliveryWorkflowService(DriverService drivers,DriverRepository driverRepository,OrderService orders,
            OrderRepository orderRepository,RestaurantRepository restaurants,DeliveryWorkflowRepository workflow,
            DeliverySettingsRepository settings,DeliveryDispatchService dispatch,PaymentService payments) {
        this.payments=java.util.Objects.requireNonNull(payments);
        this.drivers=drivers; this.driverRepository=driverRepository; this.orders=orders;
        this.orderRepository=orderRepository; this.restaurants=restaurants;
        this.workflow=workflow; this.settings=settings; this.dispatch=dispatch;
    }
    public AssignmentStrategyType getStrategy(User admin) { requireAdmin(admin); return settings.getStrategy(); }
    public DeliveryOperationResult<AssignmentStrategyType> setStrategy(User admin, AssignmentStrategyType strategy) {
        requireAdmin(admin);
        if(strategy==null) throw new DriverValidationException("Choose an assignment strategy");
        settings.setStrategy(strategy);
        return new DeliveryOperationResult<>(strategy,processQueueAfterCommit());
    }
    public DeliveryOperationResult<Driver> saveDriver(User admin, Driver original, DriverDetailsRequest request) {
        Driver saved=original==null ? drivers.addDriver(admin,request)
                : drivers.editDriver(admin,original.getId(),original.getVersion(),request);
        return new DeliveryOperationResult<>(saved,saved.isAvailable()?processQueueAfterCommit():null);
    }
    public DeliveryOperationResult<Driver> changeAvailability(User admin, Driver driver, DriverStatus status) {
        Driver saved=drivers.changeAvailability(admin,driver.getId(),driver.getVersion(),status);
        return new DeliveryOperationResult<>(saved,saved.isAvailable()?processQueueAfterCommit():null);
    }
    public Optional<Driver> getAssignedDriver(User manager, Long orderId) {
        Order order=requireOwnedOrder(manager,orderId);
        return order.getDriverId()==null?Optional.empty():driverRepository.findById(order.getDriverId());
    }
    public DeliveryOperationResult<Void> advanceOrder(User manager, Long orderId, OrderStatus expected) {
        Order order=requireOwnedOrder(manager,orderId);
        if(expected==null || order.getStatus()!=expected) throw new OrderValidationException("Order changed. Refresh and try again.");
        if(expected.isTerminal()) throw new OrderValidationException(expected.getDisplayName() + " orders cannot be modified");
        switch(expected) {
            case READY:
                if(!order.canRecordPickup()) throw new OrderValidationException("Waiting for a driver. Pickup cannot be recorded yet.");
                if(!workflow.recordPickup(orderId,manager.getId())) throw changed();
                return new DeliveryOperationResult<>(null,null);
            case OUT_FOR_DELIVERY:
                throw new PaymentValidationException("Cash collection is required before completing delivery. Use the cash-payment workflow.");
            case PENDING: case CONFIRMED: case PREPARING:
                orders.advanceManagerOrder(orderId,manager,expected);
                return new DeliveryOperationResult<>(null,expected==OrderStatus.PREPARING?processQueueAfterCommit():null);
            default: throw new OrderValidationException("No action is available for this order");
        }
    }
    public DeliveryOperationResult<com.example.smartfooddeliverysystem.model.payment.Payment> completeCashDelivery(User manager,Long orderId,CashCollectionRequest request) {
        requireOwnedOrder(manager,orderId);
        var paid=payments.collectCashAndCompleteDelivery(manager,orderId,request);
        return new DeliveryOperationResult<>(paid,processQueueAfterCommit());
    }
    public String retryDispatch(User actor) {
        if(actor==null || actor.getId()==null || !actor.isActive() || (actor.getRole()!=Role.ADMIN && actor.getRole()!=Role.MANAGER))
            throw new OrderValidationException("An active manager or admin is required");
        if(actor.getRole()==Role.MANAGER) {
            var restaurant=restaurants.findByManagerId(actor.getId()).orElseThrow(()->new OrderValidationException("Restaurant not found"));
            requireApproved(restaurant);
        }
        return tryProcessQueue();
    }
    public String recoverWaitingOrders() { return tryProcessQueue(); }
    private String processQueueAfterCommit() {
        String warning=tryProcessQueue();
        return warning==null?null:"The change was saved. " + warning;
    }
    private String tryProcessQueue() {
        try { dispatch.processWaitingOrders(); return null; }
        catch(RuntimeException e) {
            LOG.log(Level.WARNING,"Automatic dispatch failed; Ready orders remain queued",e);
            return "Automatic assignment could not finish. Ready orders remain queued; use Refresh to retry.";
        }
    }
    private Order requireOwnedOrder(User manager,Long orderId) {
        if(manager==null || manager.getId()==null || !manager.isActive() || manager.getRole()!=Role.MANAGER)
            throw new OrderValidationException("An active restaurant manager is required");
        if(orderId==null || orderId<=0) throw new OrderValidationException("Invalid order ID");
        Order order=orderRepository.findById(orderId).orElseThrow(()->new OrderValidationException("Order not found"));
        var restaurant=restaurants.findById(order.getRestaurantId()).orElseThrow(()->new OrderValidationException("Restaurant not found"));
        if(!manager.getId().equals(restaurant.getManagerId())) throw new OrderValidationException("You cannot manage another restaurant's orders");
        requireApproved(restaurant);
        return order;
    }
    private void requireApproved(com.example.smartfooddeliverysystem.model.restaurant.Restaurant restaurant) {
        if(restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.RestaurantStatus.APPROVED)
            throw new OrderValidationException("Your restaurant must be approved before managing deliveries");
    }
    private OrderValidationException changed() { return new OrderValidationException("Order, driver, or ownership changed. Refresh and try again."); }
    private void requireAdmin(User admin) {
        if(admin==null || admin.getId()==null || !admin.isActive() || admin.getRole()!=Role.ADMIN)
            throw new DriverValidationException("An active admin is required");
    }
}
