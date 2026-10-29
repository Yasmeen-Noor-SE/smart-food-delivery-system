package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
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
    private final OrderService orders;
    private final OrderRepository orderRepository;
    private final RestaurantRepository restaurants;
    private final DeliveryRepository deliveryRepository;
    private final SettingsRepository settings;
    private final PaymentService payments;
    private DriverSelectionStrategy driverSelectionStrategy = new NearestDriverStrategy();

    public synchronized void setDriverSelectionStrategy(DriverSelectionStrategy strategy) {
        driverSelectionStrategy = Objects.requireNonNull(strategy, "Driver selection strategy is required");
    }

    public synchronized Optional<Driver> selectDriver(List<Driver> drivers, double latitude, double longitude) {
        return driverSelectionStrategy.select(drivers, latitude, longitude);
    }
    public DeliveryService(DriverRepository driverRepository,OrderService orders,OrderRepository orderRepository,
            RestaurantRepository restaurants,DeliveryRepository deliveryRepository,SettingsRepository settings,
            PaymentService payments) {
        this.driverRepository=Objects.requireNonNull(driverRepository);
        this.orders=Objects.requireNonNull(orders);
        this.orderRepository=Objects.requireNonNull(orderRepository);
        this.restaurants=Objects.requireNonNull(restaurants);
        this.deliveryRepository=Objects.requireNonNull(deliveryRepository);
        this.settings=Objects.requireNonNull(settings);
        this.payments=Objects.requireNonNull(payments);
    }
    public synchronized Driver assignDriver(User actor,Long orderId,DriverSelectionStrategy strategy){
        if(actor==null || actor.getId()==null || !actor.isActive() || (actor.getRole()!=Role.ADMIN && actor.getRole()!=Role.MANAGER))throw new IllegalArgumentException("An active admin or restaurant manager is required");
        if(orderId==null || orderId<=0 || strategy==null)throw new IllegalArgumentException("Order and selection strategy are required");
        Order order=orderRepository.findById(orderId).orElseThrow(()->new IllegalArgumentException("Order not found"));
        var restaurant=restaurants.findById(order.getRestaurantId()).orElseThrow(()->new IllegalArgumentException("Restaurant not found"));
        if(actor.getRole()==Role.MANAGER && !actor.getId().equals(restaurant.getManagerId()))throw new IllegalArgumentException("You cannot assign another restaurant's order");
        if(actor.getRole()==Role.MANAGER && restaurant.getStatus()!=com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus.APPROVED)throw new IllegalArgumentException("Your restaurant must be approved before assigning drivers");
        if(order.getDriverId()!=null)throw new IllegalArgumentException("Order already has a driver");
        if(order.getStatus()!=OrderStatus.READY)throw new IllegalArgumentException("Only Ready orders can receive a driver");
        setDriverSelectionStrategy(strategy);
        return deliveryRepository.assignNext(this::selectDriver,orderId).orElseThrow(()->new IllegalArgumentException("No suitable driver is available, an earlier eligible order has priority, or the order changed. Refresh and retry.")).driver();
    }
    public synchronized int processWaitingOrders(){
        setDriverSelectionStrategy(settings.getStrategy().createStrategy());
        DriverSelectionStrategy strategy = this::selectDriver;
        int count=0;
        while(deliveryRepository.assignNext(strategy,null).isPresent())count++;
        return count;
    }
    public AssignmentStrategyType getStrategy(User admin) { requireAdmin(admin); return settings.getStrategy(); }
    public DeliveryOperationResult<AssignmentStrategyType> setStrategy(User admin, AssignmentStrategyType strategy) {
        requireAdmin(admin);
        if(strategy==null) throw new IllegalArgumentException("Choose an assignment strategy");
        settings.setStrategy(strategy);
        return new DeliveryOperationResult<>(strategy,processQueueAfterCommit());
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
        if(actor==null || actor.getId()==null || !actor.isActive() || (actor.getRole()!=Role.ADMIN && actor.getRole()!=Role.MANAGER))
            throw new IllegalArgumentException("An active manager or admin is required");
        if(actor.getRole()==Role.MANAGER) {
            var restaurant=restaurants.findByManagerId(actor.getId()).orElseThrow(()->new IllegalArgumentException("Restaurant not found"));
            requireApproved(restaurant);
        }
        return tryProcessQueue();
    }
    public String recoverWaitingOrders() { return tryProcessQueue(); }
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
        String warning=tryProcessQueue();
        return warning==null?null:"The change was saved. " + warning;
    }
    private String tryProcessQueue() {
        try { processWaitingOrders(); return null; }
        catch(RuntimeException e) {
            LOG.log(Level.WARNING,"Automatic dispatch failed; Ready orders remain queued",e);
            return "Automatic assignment could not finish. Ready orders remain queued; use Refresh to retry.";
        }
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
    private void requireAdmin(User admin) {
        if(admin==null || admin.getId()==null || !admin.isActive() || admin.getRole()!=Role.ADMIN)
            throw new IllegalArgumentException("An active admin is required");
    }
    public List<Driver> searchDrivers(User admin, String query) {
        requireAdmin(admin);
        String normalized = query == null ? "" : query.trim();
        if (normalized.length() > 255) throw new IllegalArgumentException("Search text is too long");
        return driverRepository.searchActive(normalized);
    }
    public Driver getDriver(User admin, Long id) {
        requireAdmin(admin); requireId(id);
        return driverRepository.findById(id).filter(Driver::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Driver not found"));
    }
    public Driver addDriver(User admin, DriverDetailsRequest request) {
        requireAdmin(admin);
        Driver driver = validate(null, request, 0);
        try { return driverRepository.create(driver); }
        catch (ConcurrentModificationException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }
    public Driver editDriver(User admin, Long id, long expectedVersion, DriverDetailsRequest request) {
        Driver current = getDriver(admin, id);
        requireVersion(expectedVersion);
        if (current.getStatus() == DriverStatus.BUSY) throw new IllegalArgumentException("A busy driver cannot be edited");
        if(request!=null) {
            Double range=request.remainingRangeKm();
            if(request.vehicleType()==VehicleType.ELECTRIC_VEHICLE && current.getVehicleType()==VehicleType.ELECTRIC_VEHICLE) {
                if(range!=null && !java.util.Objects.equals(range,current.getRemainingRangeKm()))
                    throw new IllegalArgumentException("Use Update range to change an existing EV's remaining range");
                range=current.getRemainingRangeKm();
            }
            DriverStatus status=request.vehicleType()!=current.getVehicleType()?DriverStatus.OFFLINE:request.status();
            request=new DriverDetailsRequest(request.fullName(),request.phoneNumber(),request.latitude(),request.longitude(),request.averageSpeedKmh(),request.vehicleType(),status,range);
        }
        Driver validated = validate(id, request, expectedVersion);
        Driver driver = Driver.create(id, validated.getFullName(), validated.getPhoneNumber(),
                current.getLatitude(), current.getLongitude(), validated.getAverageSpeedKmh(),
                validated.getVehicleType(), validated.getStatus(), current.isActive(), expectedVersion,
                current.getCreatedAt(), current.getUpdatedAt(), validated.getBaseLatitude(),
                validated.getBaseLongitude(), validated.getRemainingRangeKm());
        try {
            return driverRepository.update(driver, expectedVersion)
                    .orElseThrow(() -> new IllegalArgumentException("Driver changed or became busy. Refresh and try again."));
        } catch (ConcurrentModificationException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }
    public Driver changeAvailability(User admin, Long id, long expectedVersion, DriverStatus status) {
        Driver current = getDriver(admin, id);
        requireVersion(expectedVersion);
        if (current.getStatus()==DriverStatus.BUSY || (status!=DriverStatus.AVAILABLE && status!=DriverStatus.OFFLINE))
            throw new IllegalArgumentException("Only nonbusy drivers can change between Available and Offline");
        if(status==DriverStatus.AVAILABLE && current.getVehicleType()==VehicleType.ELECTRIC_VEHICLE && (current.getRemainingRangeKm()==null || current.getRemainingRangeKm()<=0))
            throw new IllegalArgumentException("Set a positive remaining EV range before making this driver available");
        return driverRepository.changeAvailability(id,expectedVersion,status)
                .orElseThrow(()->new IllegalArgumentException("Driver changed or became busy. Refresh and try again."));
    }

    public void deactivateDriver(User admin, Long id, long expectedVersion) {
        Driver driver = getDriver(admin, id); requireVersion(expectedVersion);
        if (driver.getStatus() == DriverStatus.BUSY) throw new IllegalArgumentException("A busy driver cannot be deactivated");
        if (!driverRepository.deactivate(id, expectedVersion))
            throw new IllegalArgumentException("Driver changed or is busy. Refresh and try again.");
    }
    private Driver validate(Long id, DriverDetailsRequest r, long version) {
        if (r == null) throw new IllegalArgumentException("Driver details are required");
        String name = r.fullName() == null ? "" : r.fullName().trim();
        String phone = r.phoneNumber() == null ? "" : r.phoneNumber().trim().replaceAll("[ ()-]", "");
        if (name.isEmpty() || name.length() > 255) throw new IllegalArgumentException("Name must contain 1–255 characters");
        if (!phone.matches("\\+?[0-9]{7,15}")) throw new IllegalArgumentException("Phone must contain 7–15 digits, with an optional leading +");
        if (!Double.isFinite(r.latitude()) || Math.abs(r.latitude()) > 90
                || !Double.isFinite(r.longitude()) || Math.abs(r.longitude()) > 180)
            throw new IllegalArgumentException("Invalid driver location");
        if (!Double.isFinite(r.averageSpeedKmh()) || r.averageSpeedKmh() <= 0 || r.averageSpeedKmh() > 200)
            throw new IllegalArgumentException("Average speed must be greater than 0 and at most 200 km/h");
        if (r.vehicleType() == null) throw new IllegalArgumentException("Vehicle type is required");
        if (r.status() != DriverStatus.AVAILABLE && r.status() != DriverStatus.OFFLINE)
            throw new IllegalArgumentException("Choose Available or Offline; Busy is set by assignment");
        if(r.remainingRangeKm()!=null && (!Double.isFinite(r.remainingRangeKm()) || r.remainingRangeKm()<0))throw new IllegalArgumentException("Remaining range must be finite and nonnegative");
        if(r.vehicleType()!=VehicleType.ELECTRIC_VEHICLE && r.remainingRangeKm()!=null)throw new IllegalArgumentException("Only electric vehicles accept remaining range");
        if(r.vehicleType()==VehicleType.ELECTRIC_VEHICLE && r.status()==DriverStatus.AVAILABLE && (r.remainingRangeKm()==null || r.remainingRangeKm()<=0))throw new IllegalArgumentException("An available electric vehicle needs a positive remaining range");
        return com.example.smartfooddeliverysystem.model.driver.Driver.create(id, name, phone, r.latitude(), r.longitude(), r.averageSpeedKmh(),
                r.vehicleType(), r.status(), true, version, null, null,r.latitude(),r.longitude(),r.remainingRangeKm());
    }
    public Driver updateRemainingRange(User admin,Long id,long version,double range){
        Driver current=getDriver(admin,id);
        requireVersion(version);
        if(current.getVehicleType()!=VehicleType.ELECTRIC_VEHICLE)throw new IllegalArgumentException("Only electric vehicles have remaining range");
        if(current.getStatus()==DriverStatus.BUSY)throw new IllegalArgumentException("A busy driver cannot be recharged");
        if(!Double.isFinite(range) || range<0)throw new IllegalArgumentException("Remaining range must be finite and nonnegative");
        return driverRepository.updateRemainingRange(id,version,range).orElseThrow(()->new IllegalArgumentException("Driver changed or became busy. Refresh and retry."));
    }
    private void requireId(Long id) { if (id == null || id <= 0) throw new IllegalArgumentException("Invalid driver ID"); }
    private void requireVersion(long version) { if (version < 0) throw new IllegalArgumentException("Invalid driver version"); }
}
