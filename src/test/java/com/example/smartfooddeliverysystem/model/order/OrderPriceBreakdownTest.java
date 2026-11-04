package com.example.smartfooddeliverysystem.model.order;

import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown.PricingRevision;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class OrderPriceBreakdownTest {
    private BigDecimal money(String value) { return new BigDecimal(value); }
    private OrderPriceBreakdown bill() {
        return new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
    }

    @Test
    void testTotalCombinesChargesAndDiscounts() {
        assertEquals(money("110.00"),bill().totalAmount());
        assertEquals(money("15.00"),bill().finalDeliveryFee());
    }

    @Test
    void testSimpleConstructorDefaultsToStandardWithoutDiscounts() {
        OrderPriceBreakdown result=new OrderPriceBreakdown(money("20"),money("5"),null);
        assertEquals(OrderType.STANDARD,result.deliveryType());
        assertEquals(money("25.00"),result.totalAmount());
        assertEquals(money("0.00"),result.foodDiscount());
        assertNull(result.revision());
        assertNull(result.promoCode());
        assertTrue(result.expressAvailable());
    }

    @Test
    void testMoneyRoundsHalfUp() {
        OrderPriceBreakdown result=new OrderPriceBreakdown(money("1.005"),money("2.004"),0.0);
        assertEquals(money("1.01"),result.foodSubtotal());
        assertEquals(money("2.00"),result.deliveryFee());
    }

    @Test
    void testFreeDeliveryThresholdRoundsHalfUp() {
        OrderPriceBreakdown result=new OrderPriceBreakdown(money("20"),money("5"),null,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,OrderType.STANDARD,null,true,money("50.005"));
        assertEquals(money("50.01"),result.freeDeliveryThreshold());
    }

    @Test
    void testSameBillDetectsChangedFoodSubtotal() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("101"),money("10"),3.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillDetectsChangedDeliveryFee() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("11"),3.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillDetectsChangedDistance() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("10"),4.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillDetectsChangedFoodDiscount() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("10"),3.0,money("6"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillDetectsChangedFreeDelivery() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("3"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillDetectsChangedPeakSurcharge() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("2"),money("4"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillDetectsChangedExpressSurcharge() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("2"),money("3"),money("5"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillDetectsChangedDeliveryType() {
        OrderPriceBreakdown original=new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("2"),money("3"),BigDecimal.ZERO,OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("2"),money("3"),BigDecimal.ZERO,OrderType.STANDARD,"SAVE",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillDetectsChangedPromoCode() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"OTHER",true,money("50"),new PricingRevision(4,8L,2L));
        assertFalse(original.sameBill(changed));
    }

    @Test
    void testSameBillRejectsNull() {
        assertFalse(bill().sameBill(null));
    }

    @Test
    void testSameBillMatchesEquivalentChargesDespiteMetadataChanges() {
        OrderPriceBreakdown original=bill();
        OrderPriceBreakdown changed=new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",false,null,new PricingRevision(5,null,null));
        assertTrue(original.sameBill(changed));
    }

    @Test
    void testSameBillHandlesNullableDistanceAndCode() {
        OrderPriceBreakdown original=new OrderPriceBreakdown(BigDecimal.TEN,BigDecimal.ONE,null);
        assertTrue(original.sameBill(new OrderPriceBreakdown(BigDecimal.TEN,BigDecimal.ONE,null)));
    }

    @Test
    void testConstructorRejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(money("-1"),money("10"),3.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L)));
    }

    @Test
    void testConstructorRejectsExcessComponent() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(money("10000000000"),money("10"),3.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L)));
    }

    @Test
    void testConstructorRejectsFoodDiscountExceedsSubtotal() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(money("100"),money("10"),3.0,money("101"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L)));
    }

    @Test
    void testConstructorRejectsDeliveryDiscountExceedsFee() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("11"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L)));
    }

    @Test
    void testConstructorRejectsScheduledPricing() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(money("100"),money("10"),3.0,money("5"),money("2"),money("3"),money("4"),OrderType.SCHEDULED,"SAVE",true,money("50"),new PricingRevision(4,8L,2L)));
    }

    @Test
    void testConstructorRejectsNanDistance() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(money("100"),money("10"),Double.NaN,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L)));
    }

    @Test
    void testConstructorRejectsNegativeDistance() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(money("100"),money("10"),-1.0,money("5"),money("2"),money("3"),money("4"),OrderType.EXPRESS,"SAVE",true,money("50"),new PricingRevision(4,8L,2L)));
    }

    @Test
    void testStandardRejectsExpressSurcharge() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(BigDecimal.TEN,BigDecimal.ONE,0.0,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ONE,OrderType.STANDARD,null,true,null));
    }

    @Test
    void testTotalAcceptsExactLimit() {
        assertEquals(OrderPriceBreakdown.MAX_ORDER_TOTAL,new OrderPriceBreakdown(OrderPriceBreakdown.MAX_ORDER_TOTAL,BigDecimal.ZERO,0.0).totalAmount());
    }

    @Test
    void testTotalRejectsAboveLimit() {
        assertThrows(IllegalArgumentException.class,()->new OrderPriceBreakdown(OrderPriceBreakdown.MAX_ORDER_TOTAL,BigDecimal.ONE,0.0));
    }

    @Test
    void testDiscountsMayExactlyOffsetCharges() {
        var result=new OrderPriceBreakdown(BigDecimal.TEN,BigDecimal.ONE,0.0,BigDecimal.TEN,BigDecimal.ONE,BigDecimal.ZERO,BigDecimal.ZERO,OrderType.STANDARD,null,true,null);
        assertEquals(money("0.00"),result.totalAmount());
    }

    @Test
    void testRevisionRejectsNegativeSettings() {
        assertThrows(IllegalArgumentException.class,()->new PricingRevision(-1,null,null));
    }

    @Test
    void testRevisionRejectsMissingPromotionVersion() {
        assertThrows(IllegalArgumentException.class,()->new PricingRevision(0,1L,null));
    }

    @Test
    void testRevisionRejectsMissingPromotionId() {
        assertThrows(IllegalArgumentException.class,()->new PricingRevision(0,null,0L));
    }

    @Test
    void testRevisionRejectsZeroPromotionId() {
        assertThrows(IllegalArgumentException.class,()->new PricingRevision(0,0L,0L));
    }

    @Test
    void testRevisionRejectsNegativePromotionVersion() {
        assertThrows(IllegalArgumentException.class,()->new PricingRevision(0,1L,-1L));
    }

    @Test
    void testRevisionAcceptsZeroVersions() {
        assertDoesNotThrow(()->new PricingRevision(0,null,null));
        assertDoesNotThrow(()->new PricingRevision(0,1L,0L));
    }
}

