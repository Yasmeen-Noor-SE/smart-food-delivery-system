package com.example.smartfooddeliverysystem.model.delivery;

import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;

class FastestDriverStrategyTest {
    private static final Instant NOW=Instant.parse("2026-11-05T11:00:00Z");
    private Driver driver(long id,double longitude,double speed,DriverStatus status) { return Driver.create(id,"Sameeh","1234567",0,longitude,speed,VehicleType.CAR,status,true,0,NOW,NOW); }

    @Test
    void testSelectsExpectedDriver() throws Exception {
        Driver near=driver(1,0.01,1,DriverStatus.AVAILABLE);
        Driver fast=driver(2,0.02,100,DriverStatus.AVAILABLE);
        assertEquals(Optional.of(fast),new FastestDriverStrategy().select(List.of(near,fast),0,0));
    }

    @Test
    void testBreaksTiesById() throws Exception {
        Driver higher=driver(2,0.01,40,DriverStatus.AVAILABLE);
        Driver lower=driver(1,0.01,40,DriverStatus.AVAILABLE);
        assertEquals(Optional.of(lower),new FastestDriverStrategy().select(List.of(higher,lower),0,0));
    }

    @Test
    void testExcludesUnavailableDriversAndHandlesEmptyList() throws Exception {
        assertTrue(new FastestDriverStrategy().select(List.of(driver(1,0,40,DriverStatus.OFFLINE)),0,0).isEmpty());
        assertTrue(new FastestDriverStrategy().select(List.of(),0,0).isEmpty());
    }
}

