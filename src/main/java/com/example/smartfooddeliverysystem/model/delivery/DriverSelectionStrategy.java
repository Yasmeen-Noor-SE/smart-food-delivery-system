package com.example.smartfooddeliverysystem.model.delivery;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import java.util.List;
import java.util.Optional;
public interface DriverSelectionStrategy {
    Optional<Driver> select(List<Driver> drivers, double restaurantLatitude, double restaurantLongitude);
}
