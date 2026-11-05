package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.repository.DriverRepository;
import com.example.smartfooddeliverysystem.service.dto.DriverDetailsRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DriverServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-05T10:00:00Z");
    private DriverRepository drivers;
    private DriverService service;
    private User admin;

    @BeforeEach
    void setUp() {
        drivers = mock(DriverRepository.class);
        service = new DriverService(drivers);
        admin = user(8L, Role.ADMIN, true);
    }

    @Test
    void testAddDriverNormalizesNameAndPhoneAndReturnsSavedDriver() {
        Driver saved = driver(VehicleType.CAR, DriverStatus.OFFLINE, null);
        when(drivers.create(any())).thenReturn(saved);
        var details = new DriverDetailsRequest("  Lama  ", " +970 (123)-4567 ", 31, 35, 50,
                VehicleType.CAR, DriverStatus.OFFLINE);

        assertSame(saved, service.addDriver(admin, details));

        ArgumentCaptor<Driver> created = ArgumentCaptor.forClass(Driver.class);
        verify(drivers).create(created.capture());
        assertAll(
                () -> assertEquals("Lama", created.getValue().getFullName()),
                () -> assertEquals("+9701234567", created.getValue().getPhoneNumber()),
                () -> assertEquals(31, created.getValue().getLatitude()),
                () -> assertEquals(35, created.getValue().getLongitude()),
                () -> assertEquals(31, created.getValue().getBaseLatitude()),
                () -> assertEquals(35, created.getValue().getBaseLongitude()),
                () -> assertEquals(50, created.getValue().getAverageSpeedKmh()),
                () -> assertTrue(created.getValue().isActive()),
                () -> assertEquals(0, created.getValue().getVersion()),
                () -> assertNull(created.getValue().getId()));
    }

    @Test
    void testAddAvailableElectricDriverAcceptsPositiveRange() {
        when(drivers.create(any())).thenAnswer(call -> call.getArgument(0));

        assertEquals(25.0, service.addDriver(admin, request(VehicleType.ELECTRIC_VEHICLE, DriverStatus.AVAILABLE, 25.0)).getRemainingRangeKm());
    }

    @Test
    void testEditDriverPreservesCurrentLocationAndUpdatesBaseLocation() {
        Driver current = arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);
        when(drivers.update(any(), eq(4L))).thenAnswer(call -> Optional.of(call.getArgument(0)));

        Driver updated = service.editDriver(admin, 9L, 4, request(VehicleType.CAR, DriverStatus.AVAILABLE, null));

        assertAll(
                () -> assertEquals(current.getLatitude(), updated.getLatitude()),
                () -> assertEquals(current.getLongitude(), updated.getLongitude()),
                () -> assertEquals(31, updated.getBaseLatitude()),
                () -> assertEquals(35, updated.getBaseLongitude()),
                () -> assertEquals("Lama", updated.getFullName()),
                () -> assertEquals(DriverStatus.AVAILABLE, updated.getStatus()),
                () -> assertEquals(4, updated.getVersion()),
                () -> assertEquals(current.getCreatedAt(), updated.getCreatedAt()),
                () -> assertEquals(current.getUpdatedAt(), updated.getUpdatedAt()));
    }

    @Test
    void testEditDriverForcesOfflineWhenVehicleTypeChanges() {
        arrangeDriver(VehicleType.CAR, DriverStatus.AVAILABLE, null);
        when(drivers.update(any(), eq(4L))).thenAnswer(call -> Optional.of(call.getArgument(0)));

        Driver updated = service.editDriver(admin, 9L, 4, request(VehicleType.BICYCLE, DriverStatus.AVAILABLE, null));

        assertEquals(VehicleType.BICYCLE, updated.getVehicleType());
        assertEquals(DriverStatus.OFFLINE, updated.getStatus());
    }

    @Test
    void testEditElectricDriverPreservesRangeWhenOmitted() {
        arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, 25.0);
        when(drivers.update(any(), eq(4L))).thenAnswer(call -> Optional.of(call.getArgument(0)));

        assertEquals(25.0, service.editDriver(admin, 9L, 4,
                request(VehicleType.ELECTRIC_VEHICLE, DriverStatus.AVAILABLE, null)).getRemainingRangeKm());
    }

    @Test
    void testEditElectricDriverRejectsRangeChangeThroughEdit() {
        arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, 25.0);

        assertThrows(IllegalArgumentException.class, () -> service.editDriver(admin, 9L, 4,
                request(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, 30.0)));
        verify(drivers, never()).update(any(), anyLong());
    }

    @Test
    void testEditDriverRejectsBusyDriver() {
        arrangeDriver(VehicleType.CAR, DriverStatus.BUSY, null);

        assertThrows(IllegalArgumentException.class,
                () -> service.editDriver(admin, 9L, 4, request(VehicleType.CAR, DriverStatus.OFFLINE, null)));
    }

    @Test
    void testEditDriverRejectsConcurrentUpdate() {
        arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class,
                () -> service.editDriver(admin, 9L, 4, request(VehicleType.CAR, DriverStatus.OFFLINE, null)));
    }

    @Test
    void testChangeAvailabilityAllowsOfflineWithoutElectricRange() {
        Driver current = arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, null);
        when(drivers.changeAvailability(9L, 4, DriverStatus.OFFLINE)).thenReturn(Optional.of(current));

        assertSame(current, service.changeAvailability(admin, 9L, 4, DriverStatus.OFFLINE));
    }

    @Test
    void testChangeAvailabilityRejectsBusyDriver() {
        arrangeDriver(VehicleType.CAR, DriverStatus.BUSY, null);

        assertThrows(IllegalArgumentException.class, () -> service.changeAvailability(admin, 9L, 4, DriverStatus.OFFLINE));
    }

    @Test
    void testChangeAvailabilityRejectsElectricDriverWithUnknownRange() {
        arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.changeAvailability(admin, 9L, 4, DriverStatus.AVAILABLE));
    }

    @Test
    void testChangeAvailabilityRejectsElectricDriverWithZeroRange() {
        arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, 0.0);

        assertThrows(IllegalArgumentException.class, () -> service.changeAvailability(admin, 9L, 4, DriverStatus.AVAILABLE));
    }

    @Test
    void testChangeAvailabilityRejectsConcurrentChange() {
        arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.changeAvailability(admin, 9L, 4, DriverStatus.AVAILABLE));
    }

    @Test
    void testDeactivateDriverDelegatesWithExpectedVersion() {
        arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);
        when(drivers.deactivate(9L, 4)).thenReturn(true);

        service.deactivateDriver(admin, 9L, 4);

        verify(drivers).deactivate(9L, 4);
    }

    @Test
    void testDeactivateDriverRejectsBusyDriver() {
        arrangeDriver(VehicleType.CAR, DriverStatus.BUSY, null);

        assertThrows(IllegalArgumentException.class, () -> service.deactivateDriver(admin, 9L, 4));
        verify(drivers, never()).deactivate(anyLong(), anyLong());
    }

    @Test
    void testDeactivateDriverRejectsConcurrentChange() {
        arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.deactivateDriver(admin, 9L, 4));
    }

    @Test
    void testUpdateRemainingRangeAcceptsZeroAndReturnsSavedDriver() {
        Driver current = arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, 25.0);
        when(drivers.updateRemainingRange(9L, 4, 0)).thenReturn(Optional.of(current));

        assertSame(current, service.updateRemainingRange(admin, 9L, 4, 0));
        verify(drivers).updateRemainingRange(9L, 4, 0);
    }

    @Test
    void testUpdateRemainingRangeRejectsNonElectricDriver() {
        arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.updateRemainingRange(admin, 9L, 4, 25));
    }

    @Test
    void testUpdateRemainingRangeRejectsBusyDriver() {
        arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.BUSY, 25.0);

        assertThrows(IllegalArgumentException.class, () -> service.updateRemainingRange(admin, 9L, 4, 25));
    }

    @Test
    void testUpdateRemainingRangeRejectsNonfiniteRange() {
        arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, 25.0);

        assertThrows(IllegalArgumentException.class, () -> service.updateRemainingRange(admin, 9L, 4, Double.NaN));
    }

    @Test
    void testUpdateRemainingRangeRejectsNegativeRange() {
        arrangeDriver(VehicleType.ELECTRIC_VEHICLE, DriverStatus.OFFLINE, 25.0);

        assertThrows(IllegalArgumentException.class, () -> service.updateRemainingRange(admin, 9L, 4, -1));
    }

    @Test
    void testSearchDriversTrimsQuery() {
        List<Driver> found = List.of(driver(VehicleType.CAR, DriverStatus.OFFLINE, null));
        when(drivers.searchActive("Samah")).thenReturn(found);

        assertSame(found, service.searchDrivers(admin, "  Samah  "));
    }

    @Test
    void testGetDriverRejectsMissingDriver() {
        assertThrows(IllegalArgumentException.class, () -> service.getDriver(admin, 9L));
    }

    @Test
    void testGetDriverRejectsInactiveDriver() {
        Driver inactive = Driver.create(9L, "Muneer", "1234567", 0, 0, 40, VehicleType.CAR,
                DriverStatus.OFFLINE, false, 4, NOW, NOW);
        when(drivers.findById(9L)).thenReturn(Optional.of(inactive));

        assertThrows(IllegalArgumentException.class, () -> service.getDriver(admin, 9L));
    }

    @Test
    void testGetDriverRejectsNullId() {
        assertThrows(IllegalArgumentException.class, () -> service.getDriver(admin, null));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsBlankName() {
        var details = new DriverDetailsRequest("  ", "1234567", 31, 35, 50, VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsShortPhone() {
        var details = new DriverDetailsRequest("Saleh", "123456", 31, 35, 50, VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsOutOfRangeLatitude() {
        var details = new DriverDetailsRequest("Dania", "1234567", 90.01, 35, 50, VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsOutOfRangeLongitude() {
        var details = new DriverDetailsRequest("Murad", "1234567", 31, -180.01, 50, VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsZeroSpeed() {
        var details = new DriverDetailsRequest("Bassam", "1234567", 31, 35, 0, VehicleType.CAR, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsMissingVehicleType() {
        var details = new DriverDetailsRequest("Suhad", "1234567", 31, 35, 50, null, DriverStatus.OFFLINE, null);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsBusyStatus() {
        var details = new DriverDetailsRequest("Ameera", "1234567", 31, 35, 50, VehicleType.CAR, DriverStatus.BUSY, null);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsNegativeRange() {
        var details = new DriverDetailsRequest("Tamara", "1234567", 31, 35, 50, VehicleType.CAR, DriverStatus.OFFLINE, -1.0);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddDriverRejectsRangeForNonElectricVehicle() {
        var details = new DriverDetailsRequest("Nada", "1234567", 31, 35, 50, VehicleType.CAR, DriverStatus.OFFLINE, 25.0);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    @Test
    void testAddAvailableElectricDriverRejectsUnknownRange() {
        var details = request(VehicleType.ELECTRIC_VEHICLE, DriverStatus.AVAILABLE, null);

        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, details));
        verifyNoInteractions(drivers);
    }

    private Driver arrangeDriver(VehicleType type, DriverStatus status, Double range) {
        Driver current = driver(type, status, range);
        when(drivers.findById(9L)).thenReturn(Optional.of(current));
        return current;
    }

    private User user(Long id, Role role, boolean active) {
        return new User(id, "user@example.test", "unused", "User", "1234567", role, active, NOW);
    }

    private Driver driver(VehicleType type, DriverStatus status, Double range) {
        return Driver.create(9L, "Original", "1234567", 30, 34, 40, type, status, true, 4,
                NOW.minusSeconds(60), NOW, 30, 34, range);
    }

    private DriverDetailsRequest request(VehicleType type, DriverStatus status, Double range) {
        return new DriverDetailsRequest("Lama", "1234567", 31, 35, 50, type, status, range);
    }

    @Test
    void testAdministrationRequiresActiveAdmin() {
        assertThrows(IllegalArgumentException.class, () -> service.searchDrivers(null, ""));
        assertThrows(IllegalArgumentException.class, () -> service.searchDrivers(user(null, Role.ADMIN, true), ""));
        assertThrows(IllegalArgumentException.class, () -> service.searchDrivers(user(8L, Role.ADMIN, false), ""));
        assertThrows(IllegalArgumentException.class, () -> service.searchDrivers(user(7L, Role.MANAGER, true), ""));
        verifyNoInteractions(drivers);
    }

    @Test
    void testEditRejectsMissingDetailsAndInvalidVersion() {
        arrangeDriver(VehicleType.CAR, DriverStatus.OFFLINE, null);
        assertThrows(IllegalArgumentException.class, () -> service.editDriver(admin, 9L, 4, null));
        assertThrows(IllegalArgumentException.class, () -> service.editDriver(admin, 9L, -1, request(VehicleType.CAR, DriverStatus.OFFLINE, null)));
        verify(drivers, never()).update(any(), anyLong());
    }

    @Test
    void testInvalidDriverDetailsAreRejectedBeforePersistence() {
        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, new DriverDetailsRequest(null, null, 0, 0, 40, VehicleType.CAR, DriverStatus.OFFLINE)));
        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, new DriverDetailsRequest("Dana", null, 0, 0, 40, VehicleType.CAR, DriverStatus.OFFLINE)));
        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, new DriverDetailsRequest("Dana", "1234567", Double.NaN, 0, 40, VehicleType.CAR, DriverStatus.OFFLINE)));
        assertThrows(IllegalArgumentException.class, () -> service.addDriver(admin, new DriverDetailsRequest("Dana", "1234567", 0, Double.NaN, 40, VehicleType.CAR, DriverStatus.OFFLINE)));
        verifyNoInteractions(drivers);
    }

}

