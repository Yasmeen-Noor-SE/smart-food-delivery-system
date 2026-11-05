package com.example.smartfooddeliverysystem.model.driver;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryTask.DeliveryRequirements;

class CarDriverTest {
    private static final Instant NOW=Instant.parse("2026-11-05T10:32:00+02:00");

    @Test
    void testDelegatesEligibilityToVehicleDistanceRules() {
        var driver=new CarDriver(1L,"mohammed","1234567",0,0,40,DriverStatus.AVAILABLE,true,0,NOW,NOW,0,0,null);
        assertEquals(VehicleType.CAR,driver.getVehicleType());
        var rules=new DriverTypeRules(VehicleType.CAR,5.0,10.0,10,0);
        assertTrue(driver.canDeliver(new DeliveryRequirements(2,3,1),rules));
        assertFalse(driver.canDeliver(new DeliveryRequirements(2,6,1),rules));
    }
}
