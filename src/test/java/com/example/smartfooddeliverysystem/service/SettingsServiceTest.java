package com.example.smartfooddeliverysystem.service;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.example.smartfooddeliverysystem.repository.SettingsRepository;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.DriverTypeRules;
import com.example.smartfooddeliverysystem.model.order.FulfillmentSettings;
import com.example.smartfooddeliverysystem.model.user.User;

class SettingsServiceTest {
    private static final Instant NOW=Instant.parse("2026-11-04T12:00:00+02:00");

    private SettingsRepository repository=mock(SettingsRepository.class);
    private SettingsService service=new SettingsService(repository);
    private User user(Long id,boolean active,User.Role role) {return new User(id,"e","h","n","p",role,active,NOW);}
    private User admin=user(1L,true,User.Role.ADMIN);
    private Map<VehicleType,DriverTypeRules> rules() {Map<VehicleType,DriverTypeRules> map=new EnumMap<>(VehicleType.class);for(VehicleType type:VehicleType.values())map.put(type,new DriverTypeRules(type,10.0,20.0,10,0));return map;}

    @Test
    void testRejectsNullAdmin() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getPricing(null));
        verifyNoInteractions(repository);
    }

    @Test
    void testRejectsMissingIdAdmin() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getPricing(user(null,true,User.Role.ADMIN)));
        verifyNoInteractions(repository);
    }

    @Test
    void testRejectsInactiveAdmin() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getPricing(user(1L,false,User.Role.ADMIN)));
        verifyNoInteractions(repository);
    }

    @Test
    void testRejectsWrongRoleAdmin() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.getPricing(user(1L,true,User.Role.CUSTOMER)));
        verifyNoInteractions(repository);
    }

    @Test
    void testDelegatesSettingsOperations() throws Exception {
        PricingSettings pricing=new PricingSettings(BigDecimal.ONE,BigDecimal.ONE,false,LocalTime.NOON,LocalTime.MIDNIGHT,BigDecimal.ONE,false,BigDecimal.ONE,false,BigDecimal.TEN,0);
        when(repository.getPricing()).thenReturn(pricing);
        when(repository.savePricing(pricing)).thenReturn(pricing);
        assertSame(pricing,service.getPricing(admin));
        assertSame(pricing,service.savePricing(admin,pricing));
        FulfillmentSettings fulfillment=new FulfillmentSettings(30,120,0);
        when(repository.getFulfillment()).thenReturn(fulfillment);
        when(repository.saveFulfillment(fulfillment)).thenReturn(fulfillment);
        assertSame(fulfillment,service.getFulfillment(admin));
        assertSame(fulfillment,service.saveFulfillment(admin,fulfillment));
        Map<VehicleType,DriverTypeRules> rules=rules();
        when(repository.getVehicleRules()).thenReturn(rules);
        when(repository.saveVehicleRules(rules)).thenReturn(rules);
        assertSame(rules,service.getVehicleRules(admin));
        assertSame(rules,service.saveVehicleRules(admin,rules));
        service.saveVehicleRules(admin,rules.get(VehicleType.CAR));
        verify(repository).saveVehicleRule(rules.get(VehicleType.CAR));
    }

    @Test
    void testRejectsIncompleteOrMismatchedRules() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.saveVehicleRules(admin,Map.of()));
        Map<VehicleType,DriverTypeRules> values=rules();
        values.put(VehicleType.CAR,values.get(VehicleType.BICYCLE));
        assertThrows(IllegalArgumentException.class,()->service.saveVehicleRules(admin,values));
    }

}
