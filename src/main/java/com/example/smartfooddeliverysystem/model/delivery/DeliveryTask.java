package com.example.smartfooddeliverysystem.model.delivery;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.DriverTypeRules;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record DeliveryTask(Long orderId, double restaurantLatitude, double restaurantLongitude,
        double customerLatitude, double customerLongitude, int itemUnits, OrderType type,
        Instant readyAt, Instant releaseAt, Driver driver) {
    public DeliveryTask(Long orderId, double restaurantLatitude, double restaurantLongitude,
            double customerLatitude, double customerLongitude, int itemUnits, OrderType type,
            Instant readyAt, Instant releaseAt) {
        this(orderId, restaurantLatitude, restaurantLongitude, customerLatitude, customerLongitude,
                itemUnits, type, readyAt, releaseAt, null);
    }

    public DeliveryTask {
        Objects.requireNonNull(orderId, "Order ID is required");
        if (orderId <= 0) throw new IllegalArgumentException("Invalid order ID");
        Objects.requireNonNull(type, "Order type is required");
        Objects.requireNonNull(readyAt, "Ready time is required");
        GeoDistance.kilometers(restaurantLatitude, restaurantLongitude, customerLatitude, customerLongitude);
        if (itemUnits < 0) throw new IllegalArgumentException("Invalid item count");
        if (type == OrderType.SCHEDULED && releaseAt == null)
            throw new IllegalArgumentException("Scheduled release time is required");
    }

    public boolean isReleased(Instant now) {
        Objects.requireNonNull(now, "Current time is required");
        return releaseAt == null || !now.isBefore(releaseAt);
    }

    public DeliveryRequirements requirementsFor(Driver candidate) {
        Objects.requireNonNull(candidate, "Driver is required");
        double pickupKm = GeoDistance.kilometers(candidate.getLatitude(), candidate.getLongitude(),
                restaurantLatitude, restaurantLongitude);
        double deliveryKm = GeoDistance.kilometers(restaurantLatitude, restaurantLongitude,
                customerLatitude, customerLongitude);
        return new DeliveryRequirements(pickupKm, deliveryKm, itemUnits);
    }

    public DeliveryRequirements requirements() {
        return requirementsFor(Objects.requireNonNull(driver, "No driver selected"));
    }

    public DeliveryTask withDriver(Driver selected) {
        return new DeliveryTask(orderId, restaurantLatitude, restaurantLongitude, customerLatitude,
                customerLongitude, itemUnits, type, readyAt, releaseAt,
                Objects.requireNonNull(selected, "Driver is required"));
    }

    public static Optional<DeliveryTask> selectNext(List<DeliveryTask> orders, List<Driver> drivers,
            Map<VehicleType, DriverTypeRules> rules, DriverSelectionStrategy strategy, Instant now) {
        Objects.requireNonNull(orders, "Waiting orders are required");
        Objects.requireNonNull(drivers, "Drivers are required");
        Objects.requireNonNull(rules, "Vehicle rules are required");
        Objects.requireNonNull(now, "Current time is required");
        Objects.requireNonNull(strategy, "Driver selection strategy is required");

        Comparator<DeliveryTask> priority = Comparator
                .comparingInt((DeliveryTask task) -> task.type() == OrderType.EXPRESS ? 0 : 1)
                .thenComparing(DeliveryTask::readyAt)
                .thenComparing(DeliveryTask::orderId);
        List<DeliveryTask> waiting = orders.stream()
                .filter(task -> task.isReleased(now))
                .sorted(priority)
                .toList();

        for (DeliveryTask task : waiting) {
            List<Driver> eligible = drivers.stream()
                    .filter((Driver candidate) -> {
                        DriverTypeRules vehicleRules = Objects.requireNonNull(
                                rules.get(candidate.getVehicleType()), "Missing vehicle rules");
                        return candidate.canDeliver(task.requirementsFor(candidate), vehicleRules);
                    })
                    .toList();
            if (eligible.isEmpty()) continue;

            Driver chosen = strategy.select(eligible, task.restaurantLatitude(), task.restaurantLongitude())
                    .orElseThrow(() -> new IllegalStateException("Selection strategy did not choose an eligible driver"));
            Driver canonical = eligible.stream()
                    .filter(candidate -> Objects.equals(candidate.getId(), chosen.getId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Selection strategy returned an ineligible driver"));
            return Optional.of(task.withDriver(canonical));
        }
        return Optional.empty();
    }

    public record DeliveryRequirements(double pickupKm, double deliveryKm, int itemUnits) {
        public DeliveryRequirements {
            if (!Double.isFinite(pickupKm) || !Double.isFinite(deliveryKm)
                    || !Double.isFinite(pickupKm + deliveryKm) || pickupKm < 0 || deliveryKm < 0 || itemUnits < 0)
                throw new IllegalArgumentException("Invalid delivery requirements");
        }

        public double totalKm() {
            return pickupKm + deliveryKm;
        }
    }
}
