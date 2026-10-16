package com.example.smartfooddeliverysystem.repository;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import java.util.List;
import java.util.Optional;
public interface DriverRepository {
    Driver create(Driver driver);
    Optional<Driver> findById(Long id);
    List<Driver> searchActive(String query);
    List<Driver> findAvailable();
    Optional<Driver> update(Driver driver, long expectedVersion);
    Optional<Driver> changeAvailability(Long id, long expectedVersion, com.example.smartfooddeliverysystem.model.driver.DriverStatus status);
    boolean deactivate(Long id, long expectedVersion);
    Optional<Driver> updateRemainingRange(Long id,long expectedVersion,double rangeKm);
}
