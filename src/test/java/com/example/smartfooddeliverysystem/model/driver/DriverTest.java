package com.example.smartfooddeliverysystem.model.driver;

import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryTask.DeliveryRequirements;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class DriverTest {
    private static final Instant CREATED=Instant.parse("2026-11-05T08:43:00+02:00");
    private static final Instant NOW=CREATED.plusSeconds(60);
    private Driver driver(VehicleType type,DriverStatus status,boolean active,Double range) {
        return Driver.create(9L,"mohammed","1234567",31,35,40,type,status,active,4,CREATED,CREATED,30,34,range);
    }
    private Driver car() { return driver(VehicleType.CAR,DriverStatus.AVAILABLE,true,null); }
    private DriverTypeRules rules(Double delivery,Double trip,int units) { return new DriverTypeRules(VehicleType.CAR,delivery,trip,units,0); }

    @Test
    void testFactoryCreatesBicycleDriver() {
        Driver result=driver(VehicleType.BICYCLE,DriverStatus.OFFLINE,true,null);
        assertInstanceOf(BicycleDriver.class,result);
        assertEquals(VehicleType.BICYCLE,result.getVehicleType());
        assertEquals("Bicycle",result.getVehicleType().getDisplayName());
    }

    @Test
    void testFactoryCreatesMotorcycleDriver() {
        Driver result=driver(VehicleType.MOTORCYCLE,DriverStatus.OFFLINE,true,null);
        assertInstanceOf(MotorcycleDriver.class,result);
        assertEquals(VehicleType.MOTORCYCLE,result.getVehicleType());
        assertEquals("Motorcycle",result.getVehicleType().getDisplayName());
    }

    @Test
    void testFactoryCreatesCarDriver() {
        Driver result=driver(VehicleType.CAR,DriverStatus.OFFLINE,true,null);
        assertInstanceOf(CarDriver.class,result);
        assertEquals(VehicleType.CAR,result.getVehicleType());
        assertEquals("Car",result.getVehicleType().getDisplayName());
    }

    @Test
    void testFactoryCreatesElectricVehicleDriver() {
        Driver result=driver(VehicleType.ELECTRIC_VEHICLE,DriverStatus.OFFLINE,true,null);
        assertInstanceOf(ElectricVehicleDriver.class,result);
        assertEquals(VehicleType.ELECTRIC_VEHICLE,result.getVehicleType());
        assertEquals("Electric Vehicle",result.getVehicleType().getDisplayName());
    }

    @Test
    void testFactoryPreservesFields() {
        Driver result=car();
        assertEquals(9L,result.getId());
        assertEquals("mohammed",result.getFullName());
        assertEquals("1234567",result.getPhoneNumber());
        assertEquals(31,result.getLatitude());
        assertEquals(35,result.getLongitude());
        assertEquals(40,result.getAverageSpeedKmh());
        assertEquals(30,result.getBaseLatitude());
        assertEquals(34,result.getBaseLongitude());
        assertEquals(4,result.getVersion());
        assertEquals(CREATED,result.getCreatedAt());
        assertEquals(CREATED,result.getUpdatedAt());
        assertNull(result.getRemainingRangeKm());
    }

    @Test
    void testFactoryDefaultsBaseToCurrentLocation() {
        Driver result=Driver.create(9L,"mohammed","1234567",31,35,40,VehicleType.CAR,DriverStatus.OFFLINE,true,0,CREATED,CREATED);
        assertEquals(31,result.getBaseLatitude());
        assertEquals(35,result.getBaseLongitude());
    }

    @Test
    void testFactoryWithExplicitBaseDefaultsRangeToNull() {
        Driver result=Driver.create(9L,"mohammed","1234567",31,35,40,VehicleType.CAR,DriverStatus.OFFLINE,true,0,CREATED,CREATED,30,34);
        assertEquals(30,result.getBaseLatitude());
        assertNull(result.getRemainingRangeKm());
    }

    @Test
    void testFactoryRejectsNegativeRange() {
        assertThrows(IllegalArgumentException.class,()->driver(VehicleType.ELECTRIC_VEHICLE,DriverStatus.OFFLINE,true,-1.0));
    }

    @Test
    void testFactoryRejectsNanRange() {
        assertThrows(IllegalArgumentException.class,()->driver(VehicleType.ELECTRIC_VEHICLE,DriverStatus.OFFLINE,true,Double.NaN));
    }

    @Test
    void testFactoryRejectsNonElectricRange() {
        assertThrows(IllegalArgumentException.class,()->driver(VehicleType.CAR,DriverStatus.OFFLINE,true,25.0));
    }

    @Test
    void testFactoryAcceptsZeroElectricRange() {
        assertEquals(0.0,driver(VehicleType.ELECTRIC_VEHICLE,DriverStatus.OFFLINE,true,0.0).getRemainingRangeKm());
    }

    @Test
    void testAVAILABLEActiveAvailability() {
        assertEquals(true,driver(VehicleType.CAR,DriverStatus.AVAILABLE,true,null).isAvailable());
    }

    @Test
    void testAVAILABLEInactiveAvailability() {
        assertEquals(false,driver(VehicleType.CAR,DriverStatus.AVAILABLE,false,null).isAvailable());
    }

    @Test
    void testBUSYActiveAvailability() {
        assertEquals(false,driver(VehicleType.CAR,DriverStatus.BUSY,true,null).isAvailable());
    }

    @Test
    void testOFFLINEActiveAvailability() {
        assertEquals(false,driver(VehicleType.CAR,DriverStatus.OFFLINE,true,null).isAvailable());
    }

    @Test
    void testCanDeliverHandlesUnlimited() {
        assertEquals(true,car().canDeliver(new DeliveryRequirements(100,100,10),rules(null,null,10)));
    }

    @Test
    void testCanDeliverHandlesExactLimits() {
        assertEquals(true,car().canDeliver(new DeliveryRequirements(2,3,10),rules(3.0,5.0,10)));
    }

    @Test
    void testCanDeliverHandlesDeliveryExceeded() {
        assertEquals(false,car().canDeliver(new DeliveryRequirements(2,3.01,10),rules(3.0,null,10)));
    }

    @Test
    void testCanDeliverHandlesTripExceeded() {
        assertEquals(false,car().canDeliver(new DeliveryRequirements(2.01,3,10),rules(null,5.0,10)));
    }

    @Test
    void testCanDeliverHandlesCapacityExceeded() {
        assertEquals(false,car().canDeliver(new DeliveryRequirements(0,0,11),rules(null,null,10)));
    }

    @Test
    void testUnavailableDriverCannotDeliver() {
        assertFalse(driver(VehicleType.CAR,DriverStatus.OFFLINE,true,null).canDeliver(new DeliveryRequirements(0,0,1),rules(null,null,10)));
    }

    @Test
    void testCanDeliverRejectsMismatchedRules() {
        assertThrows(IllegalArgumentException.class,()->car().canDeliver(new DeliveryRequirements(0,0,1),new DriverTypeRules(VehicleType.BICYCLE,5.0,null,10,0)));
    }

    @Test
    void testReserveCreatesBusyVersionedSnapshotWithoutMutatingOriginal() {
        Driver original=car();
        Driver reserved=original.reserve(new DeliveryRequirements(2,3,1),rules(null,null,10),NOW);
        assertEquals(DriverStatus.BUSY,reserved.getStatus());
        assertEquals(5,reserved.getVersion());
        assertEquals(NOW,reserved.getUpdatedAt());
        assertEquals(CREATED,reserved.getCreatedAt());
        assertEquals(original.getId(),reserved.getId());
        assertEquals(original.getFullName(),reserved.getFullName());
        assertEquals(original.getPhoneNumber(),reserved.getPhoneNumber());
        assertEquals(original.getLatitude(),reserved.getLatitude());
        assertEquals(original.getLongitude(),reserved.getLongitude());
        assertEquals(original.getBaseLatitude(),reserved.getBaseLatitude());
        assertEquals(original.getBaseLongitude(),reserved.getBaseLongitude());
        assertEquals(original.getAverageSpeedKmh(),reserved.getAverageSpeedKmh());
        assertTrue(reserved.isActive());
        assertNull(reserved.getRemainingRangeKm());
        assertEquals(DriverStatus.AVAILABLE,original.getStatus());
        assertEquals(4,original.getVersion());
    }

    @Test
    void testReserveRejectsIneligibleDriver() {
        assertThrows(IllegalArgumentException.class,()->car().reserve(new DeliveryRequirements(0,0,11),rules(null,null,10),NOW));
    }
}
