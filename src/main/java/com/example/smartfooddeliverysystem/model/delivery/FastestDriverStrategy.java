package com.example.smartfooddeliverysystem.model.delivery;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import java.util.*;

public class FastestDriverStrategy implements DriverSelectionStrategy {
    @Override public Optional<Driver> select(List<Driver> drivers, double latitude, double longitude) {
        return drivers.stream().filter(Driver::isAvailable).min(Comparator
                .comparingDouble((Driver driver) -> {
                    double distance = GeoDistance.kilometers(driver.getLatitude(), driver.getLongitude(), latitude, longitude);
                    return distance / driver.getAverageSpeedKmh();
                }).thenComparing(Driver::getId));
    }
}
