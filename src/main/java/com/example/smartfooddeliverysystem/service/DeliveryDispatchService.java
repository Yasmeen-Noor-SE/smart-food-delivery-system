package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.delivery.*;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.model.delivery.WaitingDelivery;
import java.util.*;

/** Synchronous, event-triggered dispatch. Thread scheduling belongs to the presentation layer. */
public class DeliveryDispatchService {
    private final DriverRepository drivers;
    private final DeliveryWorkflowRepository workflow;
    private final DeliveryAssignmentRepository assignments;
    private final DeliverySettingsRepository settings;

    private final OrderRepository orders;

    public DeliveryDispatchService(DriverRepository drivers, DeliveryWorkflowRepository workflow,
                                   DeliveryAssignmentRepository assignments, DeliverySettingsRepository settings,
                                   OrderRepository orders) {
        this.drivers = Objects.requireNonNull(drivers);
        this.workflow = Objects.requireNonNull(workflow);
        this.assignments = Objects.requireNonNull(assignments);
        this.settings = Objects.requireNonNull(settings);
        this.orders = Objects.requireNonNull(orders);
    }
    public int processWaitingOrders() {
        DriverSelectionStrategy strategy=settings.getStrategy().createStrategy();
        int assigned=0;
        for(WaitingDelivery order:workflow.findWaitingOrders()) {

            Order fullOrder = orders.findById(order.orderId()).orElse(null);
            if (fullOrder == null) continue;



            List<Driver> candidates=new ArrayList<>(drivers.findAvailable());
            boolean succeeded=false;

            while(!candidates.isEmpty()) {
                Optional<Driver> choice=strategy.select(candidates,order.restaurantLatitude(),order.restaurantLongitude());
                if(choice.isEmpty()) break;
                Driver driver=choice.get();
                try {
                    DriverPolicyValidator.validateAssignment(
                            driver,
                            fullOrder,
                            driver.getLatitude(),
                            driver.getLongitude(),
                            order.restaurantLatitude(),
                            order.restaurantLongitude()
                    );
                } catch (IllegalArgumentException e) {
                    candidates.removeIf(d -> d.getId().equals(driver.getId()));
                    continue;
                }
                if(assignments.tryAssign(order.orderId(),driver.getId(),driver.getVersion())) {
                    assigned++; succeeded=true; break;
                }
                candidates.removeIf(d->d.getId().equals(driver.getId()));
            }
            // Do not bypass an older waiting order if reservations failed.
            if(!succeeded) {
                List<WaitingDelivery> remaining=workflow.findWaitingOrders();
                if(!remaining.isEmpty() && remaining.get(0).orderId().equals(order.orderId())) break;
            }
        }
        return assigned;
    }
}
