package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.driver.*;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.DriverRepository;
import com.example.smartfooddeliverysystem.service.dto.DriverDetailsRequest;
import com.example.smartfooddeliverysystem.service.exception.DriverValidationException;
import java.util.List;

/** Application boundary for the future admin driver list, search, add and edit screens. */
public class DriverService {
    private final DriverRepository repository;
    public DriverService(DriverRepository repository) { this.repository = java.util.Objects.requireNonNull(repository); }
    public List<Driver> searchDrivers(User admin, String query) {
        requireAdmin(admin);
        String normalized = query == null ? "" : query.trim();
        if (normalized.length() > 255) throw new DriverValidationException("Search text is too long");
        return repository.searchActive(normalized);
    }
    public Driver getDriver(User admin, Long id) {
        requireAdmin(admin); requireId(id);
        return repository.findById(id).filter(Driver::isActive)
                .orElseThrow(() -> new DriverValidationException("Driver not found"));
    }
    public Driver addDriver(User admin, DriverDetailsRequest request) {
        requireAdmin(admin);
        Driver driver = validate(null, request, 0);
        try { return repository.create(driver); }
        catch (com.example.smartfooddeliverysystem.repository.exception.DriverConflictException e) {
            throw new DriverValidationException(e.getMessage());
        }
    }
    public Driver editDriver(User admin, Long id, long expectedVersion, DriverDetailsRequest request) {
        Driver current = getDriver(admin, id);
        requireVersion(expectedVersion);
        if (current.getStatus() == DriverStatus.BUSY) throw new DriverValidationException("A busy driver cannot be edited");
        Driver driver = validate(id, request, expectedVersion);
        try {
            return repository.update(driver, expectedVersion)
                    .orElseThrow(() -> new DriverValidationException("Driver changed or became busy. Refresh and try again."));
        } catch (com.example.smartfooddeliverysystem.repository.exception.DriverConflictException e) {
            throw new DriverValidationException(e.getMessage());
        }
    }
    public Driver changeAvailability(User admin, Long id, long expectedVersion, DriverStatus status) {
        Driver current = getDriver(admin, id);
        requireVersion(expectedVersion);
        if (current.getStatus()==DriverStatus.BUSY || (status!=DriverStatus.AVAILABLE && status!=DriverStatus.OFFLINE))
            throw new DriverValidationException("Only nonbusy drivers can change between Available and Offline");
        return repository.changeAvailability(id,expectedVersion,status)
                .orElseThrow(()->new DriverValidationException("Driver changed or became busy. Refresh and try again."));
    }

    public void deactivateDriver(User admin, Long id, long expectedVersion) {
        Driver driver = getDriver(admin, id); requireVersion(expectedVersion);
        if (driver.getStatus() == DriverStatus.BUSY) throw new DriverValidationException("A busy driver cannot be deactivated");
        if (!repository.deactivate(id, expectedVersion))
            throw new DriverValidationException("Driver changed or is busy. Refresh and try again.");
    }
    private Driver validate(Long id, DriverDetailsRequest r, long version) {
        if (r == null) throw new DriverValidationException("Driver details are required");
        String name = r.fullName() == null ? "" : r.fullName().trim();
        String phone = r.phoneNumber() == null ? "" : r.phoneNumber().trim().replaceAll("[ ()-]", "");
        if (name.isEmpty() || name.length() > 255) throw new DriverValidationException("Name must contain 1–255 characters");
        if (!phone.matches("\\+?[0-9]{7,15}")) throw new DriverValidationException("Phone must contain 7–15 digits, with an optional leading +");
        if (!Double.isFinite(r.latitude()) || Math.abs(r.latitude()) > 90
                || !Double.isFinite(r.longitude()) || Math.abs(r.longitude()) > 180)
            throw new DriverValidationException("Invalid driver location");
        if (!Double.isFinite(r.averageSpeedKmh()) || r.averageSpeedKmh() <= 0 || r.averageSpeedKmh() > 200)
            throw new DriverValidationException("Average speed must be greater than 0 and at most 200 km/h");
        if (r.vehicleType() == null) throw new DriverValidationException("Vehicle type is required");
        if (r.status() != DriverStatus.AVAILABLE && r.status() != DriverStatus.OFFLINE)
            throw new DriverValidationException("Choose Available or Offline; Busy is set by assignment");
        return new Driver(id, name, phone, r.latitude(), r.longitude(), r.averageSpeedKmh(),
                r.vehicleType(), r.status(), true, version, null, null);
    }
    private void requireAdmin(User user) {
        if (user == null || user.getId() == null || !user.isActive() || user.getRole() != Role.ADMIN)
            throw new DriverValidationException("An active admin account is required");
    }
    private void requireId(Long id) { if (id == null || id <= 0) throw new DriverValidationException("Invalid driver ID"); }
    private void requireVersion(long version) { if (version < 0) throw new DriverValidationException("Invalid driver version"); }
}
