package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.delivery.DeliveryPricingStrategy;
import com.example.smartfooddeliverysystem.model.delivery.PricingSettings;
import com.example.smartfooddeliverysystem.model.order.Order.OrderType;
import com.example.smartfooddeliverysystem.model.order.OrderPriceBreakdown;
import com.example.smartfooddeliverysystem.model.promotion.DiscountStrategy;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import com.example.smartfooddeliverysystem.repository.SettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderPricingServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-04T12:00:00+02:00");
    private SettingsRepository settings;
    private PromotionService promotions;
    private OrderPricingService service;

    @BeforeEach
    void setUp() {
        settings = mock(SettingsRepository.class);
        promotions = mock(PromotionService.class);
        ApplicationTime time = new ApplicationTime(Clock.fixed(NOW, ZoneOffset.ofHours(2)), ZoneOffset.ofHours(2));
        service = new OrderPricingService(null, settings, promotions, time);
    }

    @Test
    void testCalculateDeliveryFeeDelegatesToSelectedStrategy() {
        DeliveryPricingStrategy pricing = mock(DeliveryPricingStrategy.class);
        when(pricing.calculateFee(3)).thenReturn(new BigDecimal("8.00"));
        service.setDeliveryPricingStrategy(pricing);

        assertEquals(new BigDecimal("8.00"), service.calculateDeliveryFee(3));
        verify(pricing).calculateFee(3);
    }

    @Test
    void testCalculateDeliveryFeeRejectsMissingStrategy() {
        assertThrows(IllegalStateException.class, () -> service.calculateDeliveryFee(3));
    }

    @Test
    void testCalculateDiscountDelegatesToSelectedStrategy() {
        DiscountStrategy discount = mock(DiscountStrategy.class);
        when(discount.calculateDiscount(BigDecimal.TEN, BigDecimal.ONE)).thenReturn(new BigDecimal("2"));
        service.setDiscountStrategy(discount);

        assertEquals(new BigDecimal("2"), service.calculateDiscount(BigDecimal.TEN, BigDecimal.ONE));
        verify(discount).calculateDiscount(BigDecimal.TEN, BigDecimal.ONE);
    }

    @Test
    void testCalculateDiscountRejectsMissingStrategy() {
        assertThrows(IllegalStateException.class, () -> service.calculateDiscount(BigDecimal.TEN, BigDecimal.ONE));
    }

    @Test
    void testPriceCalculatesDistanceBasedStandardFeeAndRevision() {
        when(settings.getPricing()).thenReturn(pricing(false, true, false));

        var bill = service.price(1L, new BigDecimal("20"), 3, OrderType.STANDARD, null);

        assertAll(
                () -> assertEquals(new BigDecimal("11.00"), bill.deliveryFee()),
                () -> assertEquals(new BigDecimal("31.00"), bill.totalAmount()),
                () -> assertEquals(new OrderPriceBreakdown.PricingRevision(4, null, null), bill.revision()),
                () -> assertNull(bill.freeDeliveryThreshold()));
        verifyNoInteractions(promotions);
    }

    @Test
    void testPriceCombinesPeakExpressFreeDeliveryAndPromotion() {
        when(settings.getPricing()).thenReturn(pricing(true, true, true));
        Promotion promotion = new Promotion(8L, 1L, "SAVE10", BigDecimal.TEN, BigDecimal.ZERO,
                null, LocalDate.of(2026, 12, 31), true, 2);
        when(promotions.redeem("save10", 1L, new BigDecimal("100"))).thenReturn(promotion);

        var bill = service.price(1L, new BigDecimal("100"), 3, OrderType.EXPRESS, "save10");

        assertAll(
                () -> assertEquals(new BigDecimal("11.00"), bill.deliveryFee()),
                () -> assertEquals(new BigDecimal("11.00"), bill.peakSurcharge()),
                () -> assertEquals(new BigDecimal("3.00"), bill.expressSurcharge()),
                () -> assertEquals(new BigDecimal("11.00"), bill.freeDeliverySaving()),
                () -> assertEquals(new BigDecimal("10.00"), bill.foodDiscount()),
                () -> assertEquals(new BigDecimal("104.00"), bill.totalAmount()),
                () -> assertEquals("SAVE10", bill.promoCode()),
                () -> assertEquals(new BigDecimal("50.00"), bill.freeDeliveryThreshold()),
                () -> assertEquals(new OrderPriceBreakdown.PricingRevision(4, 8L, 2L), bill.revision()));
        verify(promotions).redeem("save10", 1L, new BigDecimal("100"));
    }

    @Test
    void testPriceIgnoresBlankPromotionCode() {
        when(settings.getPricing()).thenReturn(pricing(false, true, false));

        assertNull(service.price(1L, BigDecimal.TEN, 0, OrderType.STANDARD, "  ").promoCode());
        verifyNoInteractions(promotions);
    }

    @Test
    void testPriceRejectsDisabledExpressDelivery() {
        when(settings.getPricing()).thenReturn(pricing(false, false, false));

        assertThrows(IllegalArgumentException.class,
                () -> service.price(1L, BigDecimal.TEN, 0, OrderType.EXPRESS, null));
    }

    @Test
    void testPriceAllowsStandardWhenExpressDisabled() {
        when(settings.getPricing()).thenReturn(pricing(false, false, false));

        assertFalse(service.price(1L, BigDecimal.TEN, 0, OrderType.STANDARD, null).expressAvailable());
    }

    @Test
    void testPriceRestoresPreviousStrategiesAfterSuccess() {
        when(settings.getPricing()).thenReturn(pricing(false, true, false));
        service.setDeliveryPricingStrategy(distance -> new BigDecimal("77"));
        service.setDiscountStrategy((subtotal, fee) -> new BigDecimal("9"));

        service.price(1L, BigDecimal.TEN, 0, OrderType.STANDARD, null);

        assertEquals(new BigDecimal("77"), service.calculateDeliveryFee(0));
        assertEquals(new BigDecimal("9"), service.calculateDiscount(BigDecimal.TEN, BigDecimal.ONE));
    }

    @Test
    void testPriceRestoresPreviousStrategiesAfterPromotionFailure() {
        when(settings.getPricing()).thenReturn(pricing(false, true, false));
        service.setDeliveryPricingStrategy(distance -> new BigDecimal("77"));
        service.setDiscountStrategy((subtotal, fee) -> new BigDecimal("9"));
        var failure = new IllegalArgumentException("Expired promotion");
        when(promotions.redeem("OLD", 1L, BigDecimal.TEN)).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalArgumentException.class,
                () -> service.price(1L, BigDecimal.TEN, 0, OrderType.STANDARD, "OLD")));

        assertEquals(new BigDecimal("77"), service.calculateDeliveryFee(0));
        assertEquals(new BigDecimal("9"), service.calculateDiscount(BigDecimal.TEN, BigDecimal.ONE));
    }

    private PricingSettings pricing(boolean peak, boolean express, boolean freeDelivery) {
        return new PricingSettings(new BigDecimal("5"), new BigDecimal("2"), peak,
                LocalTime.of(11, 0), LocalTime.of(13, 0), new BigDecimal("2"),
                express, new BigDecimal("3"), freeDelivery, new BigDecimal("50"), 4);
    }

}
