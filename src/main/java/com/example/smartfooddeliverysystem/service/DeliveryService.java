package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;

import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.order.*;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.service.dto.*;
import java.util.*;
import java.util.Observer;
import java.util.Observable;
import java.util.logging.*;

public class DeliveryService implements Observer {
    private static final Logger LOG=Logger.getLogger(DeliveryService.class.getName());
    private final DriverRepository driverRepository;
    private final DriverService drivers;
    private final DispatchService dispatch;
    private final OrderService orders;
    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurants;
    private final DeliveryRepository deliveryRepository;
    private final PaymentService payments;

    public synchronized void setDriverSelectionStrategy(DriverSelectionStrategy strategy) {
        dispatch.setDriverSelectionStrategy(strategy);
    }

    public synchronized Optional<Driver> selectDriver(List<Driver> drivers, double latitude, double longitude) {
        return dispatch.selectDriver(drivers,latitude,longitude);
    }
    public DeliveryService(DriverRepository driverRepository,OrderService orders,OrderRepository orderRepository,
            RestaurantRepository restaurants,DeliveryRepository deliveryRepository,SettingsRepository settings,
            PaymentService payments) {
        this.driverRepository=Objects.requireNonNull(driverRepository);
        this.drivers=new DriverService(driverRepository);
        this.orders=Objects.requireNonNull(orders);
        this.orderRepository=Objects.requireNonNull(orderRepository);
        this.restaurants=Objects.requireNonNull(restaurants);
        this.deliveryRepository=Objects.requireNonNull(deliveryRepository);
        this.payments=Objects.requireNonNull(payments);
        this.dispatch=new DispatchService(orderRepository,restaurants,deliveryRepository,settings);
    }
    public synchronized Driver assignDriver(User actor,Long orderId,DriverSelectionStrategy strategy){
        return dispatch.assignDriver(actor,orderId,strategy);
    }
    public synchronized int processWaitingOrders(){
        return dispatch.processWaitingOrders();
    }
    public AssignmentStrategyType getStrategy(User admin) {
        return dispatch.getStrategy(admin);
    }
    public DeliveryOperationResult<AssignmentStrategyType> setStrategy(User admin, AssignmentStrategyType strategy) {
        return dispatch.setStrategy(admin,strategy);
    }
    public DeliveryOperationResult<Driver> saveDriver(User admin, Driver original, DriverDetailsRequest request) {
        Driver saved=original==null ? addDriver(admin,request)
                : editDriver(admin,original.getId(),original.getVersion(),request);
        return new DeliveryOperationResult<>(saved,notifyDriverAvailable(saved));
    }
    public DeliveryOperationResult<Driver> changeAvailability(User admin, Driver driver, DriverStatus status) {
        Driver saved=changeAvailability(admin,driver.getId(),driver.getVersion(),status);
        return new DeliveryOperationResult<>(saved,notifyDriverAvailable(saved));
    }
    public Optional<Driver> getAssignedDriver(User manager, Long orderId) {
        Order order=requireOwnedOrder(manager,orderId);
        return order.getDriverId()==null?Optional.empty():driverRepository.findById(order.getDriverId());
    }
    public DeliveryOperationResult<Void> advanceOrder(User manager, Long orderId, OrderStatus expected) {
        Order order=requireOwnedOrder(manager,orderId);
        if(expected==null || order.getStatus()!=expected) throw new IllegalArgumentException("Order changed. Refresh and try again.");
        if(expected.isTerminal()) throw new IllegalArgumentException(expected.getDisplayName() + " orders cannot be modified");
        switch(expected) {
            case READY:
                if(!order.canRecordPickup()) throw new IllegalArgumentException("Waiting for a driver. Pickup cannot be recorded yet.");
                if(!deliveryRepository.recordPickup(orderId,manager.getId())) throw changed();
                return new DeliveryOperationResult<>(null,null);
            case OUT_FOR_DELIVERY:
                throw new IllegalArgumentException("Cash collection is required before completing delivery. Use the cash-payment workflow.");
            case PENDING: case CONFIRMED: case PREPARING:
                orders.advanceManagerOrder(orderId,manager,expected);
                return new DeliveryOperationResult<>(null,expected==OrderStatus.PREPARING?processQueueAfterCommit():null);
            default: throw new IllegalArgumentException("No action is available for this order");
        }
    }
    public DeliveryOperationResult<com.example.smartfooddeliverysystem.model.payment.Payment> completeCashDelivery(User manager,Long orderId,java.math.BigDecimal cashReceived,boolean collectionConfirmed) {
        requireOwnedOrder(manager,orderId);
        var paid=payments.collectCashAndCompleteDelivery(manager,orderId,cashReceived,collectionConfirmed);
        return new DeliveryOperationResult<>(paid,processQueueAfterCommit());
    }
    public String retryDispatch(User actor) {
        return dispatch.retryDispatch(actor);
    }
    public String recoverWaitingOrders() {
        return dispatch.recoverWaitingOrders();
    }
    public static final class DriverAvailability extends Observable {
        private final Driver driver;
        private String warning;

        public DriverAvailability(Driver driver) {
            this.driver = Objects.requireNonNull(driver);
        }

        public Driver getDriver() { return driver; }
        public String getWarning() { return warning; }

        public void available() {
            if (driver.isAvailable()) {
                setChanged();
                notifyObservers();
            }
        }
    }

    private String notifyDriverAvailable(Driver driver) {
        DriverAvailability change = new DriverAvailability(driver);
        change.addObserver(this);
        change.available();
        return change.getWarning();
    }

    @Override
    public void update(Observable subject, Object argument) {
        if (!(subject instanceof DriverAvailability change))
            throw new IllegalArgumentException("A driver availability subject is required");
        change.warning = processQueueAfterCommit();
    }

    private String processQueueAfterCommit() {
        return dispatch.processQueueAfterCommit();
    }

    private Order requireOwnedOrder(User manager,Long orderId) {
        if(manager==null || manager.getId()==null || !manager.isActive() || manager.getRole()!=Role.MANAGER)
            throw new IllegalArgumentException("An active restaurant manager is required");
        if(orderId==null || orderId<=0) throw new IllegalArgumentException("Invalid order ID");
        Order order=orderRepository.findById(orderId).orElseThrow(()->new IllegalArgumentException("Order not found"));
        var restaurant=restaurants.findById(order.getRestaurantId()).orElseThrow(()->new IllegalArgumentException("Restaurant not found"));
        if(!manager.getId().equals(restaurant.getManagerId())) throw new IllegalArgumentException("You cannot manage another restaurant's orders");
        requireApproved(restaurant);
        return order;
    }
    private void requireApproved(com.example.smartfooddeliverysystem.model.restaurant.Restaurant restaurant) {
        if(restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus.APPROVED)
            throw new IllegalArgumentException("Your restaurant must be approved before managing deliveries");
    }
    private IllegalArgumentException changed() { return new IllegalArgumentException("Order, driver, or ownership changed. Refresh and try again."); }

    public List<Driver> searchDrivers(User admin, String query) {
        return drivers.searchDrivers(admin,query);
    }
    public Driver getDriver(User admin, Long id) {
        return drivers.getDriver(admin,id);
    }
    public Driver addDriver(User admin, DriverDetailsRequest request) {
        return drivers.addDriver(admin,request);
    }
    public Driver editDriver(User admin, Long id, long expectedVersion, DriverDetailsRequest request) {
        return drivers.editDriver(admin,id,expectedVersion,request);
    }
    public Driver changeAvailability(User admin, Long id, long expectedVersion, DriverStatus status) {
        return drivers.changeAvailability(admin,id,expectedVersion,status);
    }

    public void deactivateDriver(User admin, Long id, long expectedVersion) {
        drivers.deactivateDriver(admin,id,expectedVersion);
    }

    public Driver updateRemainingRange(User admin,Long id,long version,double range){
        return drivers.updateRemainingRange(admin,id,version,range);
    }

}
