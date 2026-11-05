package com.example.smartfooddeliverysystem.model.driver;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;

class DriverTypeRulesTest {

    @Test
    void testRejectsMissingBicycleLimit() {
        assertThrows(IllegalArgumentException.class,()->new DriverTypeRules(VehicleType.BICYCLE,null,null,1,0));
    }

    @Test
    void testRejectsMissingMotorcycleLimit() {
        assertThrows(IllegalArgumentException.class,()->new DriverTypeRules(VehicleType.MOTORCYCLE,null,null,1,0));
    }

    @Test
    void testRejectsZeroCapacity() {
        assertThrows(IllegalArgumentException.class,()->new DriverTypeRules(VehicleType.CAR,null,null,0,0));
    }

    @Test
    void testRejectsNegativeVersion() {
        assertThrows(IllegalArgumentException.class,()->new DriverTypeRules(VehicleType.CAR,null,null,1,-1));
    }

    @Test
    void testRejectsZeroDistance() {
        assertThrows(IllegalArgumentException.class,()->new DriverTypeRules(VehicleType.CAR,0.0,null,1,0));
    }

    @Test
    void testRejectsInfiniteDistance() {
        assertThrows(IllegalArgumentException.class,()->new DriverTypeRules(VehicleType.CAR,Double.POSITIVE_INFINITY,null,1,0));
    }

    @Test
    void testRejectsNegativeTrip() {
        assertThrows(IllegalArgumentException.class,()->new DriverTypeRules(VehicleType.CAR,null,-1.0,1,0));
    }

    @Test
    void testAcceptsOptionalAndRequiredLimits() {
        assertDoesNotThrow(()->new DriverTypeRules(VehicleType.CAR,null,null,1,0));
        assertDoesNotThrow(()->new DriverTypeRules(VehicleType.BICYCLE,5.0,10.0,10,1));
    }
}
