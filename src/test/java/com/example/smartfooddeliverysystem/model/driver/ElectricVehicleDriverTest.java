package com.example.smartfooddeliverysystem.model.driver;

import org.junit.jupiter.api.*;
import java.time.*;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.DriverTypeRules;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.delivery.DeliveryTask.DeliveryRequirements;
import static org.junit.jupiter.api.Assertions.*;

class ElectricVehicleDriverTest {
    private static final Instant NOW=Instant.parse("2026-11-05T14:08:00+02:00");
    private Driver driver(Double range) { return Driver.create(9L,"mohammed","1234567",0,0,40,VehicleType.ELECTRIC_VEHICLE,DriverStatus.AVAILABLE,true,4,NOW,NOW,0,0,range); }
    private DriverTypeRules rules(Double delivery,Double trip) { return new DriverTypeRules(VehicleType.ELECTRIC_VEHICLE,delivery,trip,10,0); }

    @Test
    void testEligibilityUnknown() throws Exception {
        assertEquals(false,driver(null).canDeliver(new DeliveryRequirements(2,3,1),rules(null,null)));
    }

    @Test
    void testEligibilityInsufficient() throws Exception {
        assertEquals(false,driver(4.0).canDeliver(new DeliveryRequirements(2,3,1),rules(null,null)));
    }

    @Test
    void testEligibilityExact() throws Exception {
        assertEquals(true,driver(5.0).canDeliver(new DeliveryRequirements(2,3,1),rules(null,null)));
    }

    @Test
    void testEligibilityDistanceLimit() throws Exception {
        assertEquals(false,driver(10.0).canDeliver(new DeliveryRequirements(2,3,1),rules(2.0,null)));
    }

    @Test
    void testEligibilityTripLimit() throws Exception {
        assertEquals(false,driver(10.0).canDeliver(new DeliveryRequirements(2,3,1),rules(null,4.0)));
    }

    @Test
    void testReservationDeductsWholeTrip() throws Exception {
        Driver original=driver(10.0);
        Driver reserved=original.reserve(new DeliveryRequirements(2,3,1),rules(null,null),NOW);
        assertEquals(5.0,reserved.getRemainingRangeKm());
        assertEquals(10.0,original.getRemainingRangeKm());
    }

    @Test
    void testExactRangeReservationLeavesZero() throws Exception {
        assertEquals(0.0,driver(5.0).reserve(new DeliveryRequirements(2,3,1),rules(null,null),NOW).getRemainingRangeKm());
    }
}
