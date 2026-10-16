package com.example.smartfooddeliverysystem.model.delivery;
import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.order.OrderType;
import java.time.Instant;
import java.util.*;
public final class DispatchPlanner {
    public Optional<DispatchPlan> plan(List<DispatchOrder> orders,List<Driver> drivers,Map<VehicleType,DriverTypeRules> rules,
            DriverSelectionStrategy strategy,Instant now){
        Objects.requireNonNull(strategy);Objects.requireNonNull(now);
        List<DispatchOrder> sorted=orders.stream().filter(o->o.isReleased(now)).sorted(Comparator
            .comparingInt((DispatchOrder o)->o.type()==OrderType.EXPRESS?0:1).thenComparing(DispatchOrder::readyAt).thenComparing(DispatchOrder::orderId)).toList();
        for(DispatchOrder order:sorted){
            List<Driver> eligible=drivers.stream().filter(d->d.assess(order.requirementsFor(d),Objects.requireNonNull(rules.get(d.getVehicleType()),"Missing vehicle rules")).eligible()).toList();
            if(eligible.isEmpty())continue;
            Driver chosen=strategy.select(eligible,order.restaurantLatitude(),order.restaurantLongitude())
                .orElseThrow(()->new IllegalStateException("Selection strategy did not choose an eligible driver"));
            Driver canonical=eligible.stream().filter(d->Objects.equals(d.getId(),chosen.getId())).findFirst()
                .orElseThrow(()->new IllegalArgumentException("Selection strategy returned an ineligible driver"));
            return Optional.of(new DispatchPlan(order.orderId(),canonical,order.requirementsFor(canonical)));
        }
        return Optional.empty();
    }
}
