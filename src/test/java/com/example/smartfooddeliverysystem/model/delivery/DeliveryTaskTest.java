package com.example.smartfooddeliverysystem.model.delivery;

import com.example.smartfooddeliverysystem.model.driver.Driver;
import com.example.smartfooddeliverysystem.model.driver.Driver.VehicleType;
import com.example.smartfooddeliverysystem.model.driver.Driver.DriverStatus;
import com.example.smartfooddeliverysystem.model.driver.DriverTypeRules;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeliveryTaskTest {
    private static final Instant NOW=Instant.parse("2026-11-06T09:26:00+02:00");
    private Driver driver(Long id) { return Driver.create(id,"sami","1234567",0,0,40,VehicleType.CAR,DriverStatus.AVAILABLE,true,4,NOW,NOW); }
    private DeliveryTask task(Long id,OrderType type,Instant ready,Instant release,int units) { return new DeliveryTask(id,0,0,0,0,units,type,ready,release); }
    private Map<VehicleType,DriverTypeRules> rules() { return Map.of(VehicleType.CAR,new DriverTypeRules(VehicleType.CAR,null,null,10,0)); }
    private Optional<DeliveryTask> select(List<DeliveryTask> tasks,List<Driver> drivers) { return DeliveryTask.selectNext(tasks,drivers,rules(),new NearestDriverStrategy(),NOW); }

    @Test
    void testConstructorRejectsZeroId() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask(0L,0,0,0,0,1,OrderType.STANDARD,NOW,null));
    }

    @Test
    void testConstructorRejectsNegativeUnits() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask(1L,0,0,0,0,-1,OrderType.STANDARD,NOW,null));
    }

    @Test
    void testConstructorRejectsScheduledWithoutRelease() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask(1L,0,0,0,0,1,OrderType.SCHEDULED,NOW,null));
    }

    @Test
    void testConstructorRejectsInvalidCoordinates() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask(1L,91,0,0,0,1,OrderType.STANDARD,NOW,null));
    }

    @Test
    void testReleaseBoundaryIsInclusive() {
        DeliveryTask task=task(1L,OrderType.SCHEDULED,NOW,NOW,0);
        assertFalse(task.isReleased(NOW.minusNanos(1)));
        assertTrue(task.isReleased(NOW));
        assertTrue(task.isReleased(NOW.plusNanos(1)));
    }

    @Test
    void testUnscheduledTaskIsReleased() {
        assertTrue(task(1L,OrderType.STANDARD,NOW,null,0).isReleased(NOW));
    }

    @Test
    void testWithDriverPreservesTaskAndLeavesOriginalUnassigned() {
        DeliveryTask original=task(1L,OrderType.STANDARD,NOW,null,2);
        Driver selected=driver(9L);
        DeliveryTask assigned=original.withDriver(selected);
        assertSame(selected,assigned.driver());
        assertNull(original.driver());
        assertEquals(original, new DeliveryTask(assigned.orderId(),assigned.restaurantLatitude(),assigned.restaurantLongitude(),assigned.customerLatitude(),assigned.customerLongitude(),assigned.itemUnits(),assigned.type(),assigned.readyAt(),assigned.releaseAt()));
        assertEquals(new DeliveryTask.DeliveryRequirements(0,0,2),assigned.requirements());
    }

    @Test
    void testRequirementsCalculatePickupAndDeliveryLegs() {
        DeliveryTask task=new DeliveryTask(1L,0,1,0,2,3,OrderType.STANDARD,NOW,null);
        var trip=task.requirementsFor(driver(9L));
        assertEquals(111.195,trip.pickupKm(),0.01);
        assertEquals(111.195,trip.deliveryKm(),0.01);
        assertEquals(222.39,trip.totalKm(),0.02);
        assertEquals(3,trip.itemUnits());
    }

    @Test
    void testRequirementsRejectsMissingDriver() {
        assertThrows(NullPointerException.class,()->task(1L,OrderType.STANDARD,NOW,null,1).requirements());
    }

    @Test
    void testExpressOrderHasPriorityOverOlderStandard() {
        DeliveryTask standard=task(1L,OrderType.STANDARD,NOW.minusSeconds(60),null,1);
        DeliveryTask express=task(2L,OrderType.EXPRESS,NOW,null,1);
        assertEquals(2L,select(List.of(standard,express),List.of(driver(9L))).orElseThrow().orderId());
    }

    @Test
    void testOlderReadyTimeHasPriority() {
        assertEquals(2L,select(List.of(task(1L,OrderType.STANDARD,NOW,null,1),task(2L,OrderType.STANDARD,NOW.minusSeconds(1),null,1)),List.of(driver(9L))).orElseThrow().orderId());
    }

    @Test
    void testLowerOrderIdBreaksReadyTimeTie() {
        assertEquals(1L,select(List.of(task(2L,OrderType.STANDARD,NOW,null,1),task(1L,OrderType.STANDARD,NOW,null,1)),List.of(driver(9L))).orElseThrow().orderId());
    }

    @Test
    void testUnreleasedTaskIsSkipped() {
        assertTrue(select(List.of(task(1L,OrderType.SCHEDULED,NOW,NOW.plusSeconds(1),1)),List.of(driver(9L))).isEmpty());
    }

    @Test
    void testIneligibleEarlierOrderDoesNotBlockLaterEligibleOrder() {
        assertEquals(2L,select(List.of(task(1L,OrderType.EXPRESS,NOW,null,11),task(2L,OrderType.STANDARD,NOW,null,1)),List.of(driver(9L))).orElseThrow().orderId());
    }

    @Test
    void testEmptyQueueReturnsEmpty() {
        assertTrue(select(List.of(),List.of(driver(9L))).isEmpty());
    }

    @Test
    void testNoEligibleDriversReturnsEmpty() {
        assertTrue(select(List.of(task(1L,OrderType.STANDARD,NOW,null,1)),List.of()).isEmpty());
    }

    @Test
    void testMissingVehicleRulesIsRejected() {
        assertThrows(NullPointerException.class,()->DeliveryTask.selectNext(List.of(task(1L,OrderType.STANDARD,NOW,null,1)),List.of(driver(9L)),Map.of(),new NearestDriverStrategy(),NOW));
    }

    @Test
    void testStrategyRejectsEmptyChoice() {
        DriverSelectionStrategy strategy=mock(DriverSelectionStrategy.class);
        when(strategy.select(anyList(),anyDouble(),anyDouble())).thenReturn(Optional.empty());
        assertThrows(IllegalStateException.class,()->DeliveryTask.selectNext(List.of(task(1L,OrderType.STANDARD,NOW,null,1)),List.of(driver(9L)),rules(),strategy,NOW));
    }

    @Test
    void testStrategyRejectsIneligibleChoice() {
        DriverSelectionStrategy strategy=mock(DriverSelectionStrategy.class);
        when(strategy.select(anyList(),anyDouble(),anyDouble())).thenReturn(Optional.of(driver(99L)));
        assertThrows(IllegalArgumentException.class,()->DeliveryTask.selectNext(List.of(task(1L,OrderType.STANDARD,NOW,null,1)),List.of(driver(9L)),rules(),strategy,NOW));
    }

    @Test
    void testStrategyResultResolvesCanonicalEligibleDriver() {
        Driver canonical=driver(9L);
        DriverSelectionStrategy strategy=mock(DriverSelectionStrategy.class);
        when(strategy.select(anyList(),anyDouble(),anyDouble())).thenReturn(Optional.of(driver(9L)));
        DeliveryTask result=DeliveryTask.selectNext(List.of(task(1L,OrderType.STANDARD,NOW,null,1)),List.of(driver(8L),canonical),rules(),strategy,NOW).orElseThrow();
        assertSame(canonical,result.driver());
    }

    @Test
    void testRequirementsRejectsNanPickup() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask.DeliveryRequirements(Double.NaN,0,0));
    }

    @Test
    void testRequirementsRejectsNanDelivery() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask.DeliveryRequirements(0,Double.NaN,0));
    }

    @Test
    void testRequirementsRejectsOverflowTotal() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask.DeliveryRequirements(Double.MAX_VALUE,Double.MAX_VALUE,0));
    }

    @Test
    void testRequirementsRejectsNegativePickup() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask.DeliveryRequirements(-1,0,0));
    }

    @Test
    void testRequirementsRejectsNegativeDelivery() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask.DeliveryRequirements(0,-1,0));
    }

    @Test
    void testRequirementsRejectsNegativeUnits() {
        assertThrows(IllegalArgumentException.class,()->new DeliveryTask.DeliveryRequirements(0,0,-1));
    }

    @Test
    void testRequirementsAcceptZeroBoundaries() {
        assertEquals(0,new DeliveryTask.DeliveryRequirements(0,0,0).totalKm());
    }
}
