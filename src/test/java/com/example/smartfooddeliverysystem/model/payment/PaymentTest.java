package com.example.smartfooddeliverysystem.model.payment;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class PaymentTest {
    private static final Instant NOW=Instant.parse("2026-11-06T01:00:00Z");
    private BigDecimal n(String value) { return new BigDecimal(value); }
    private Payment unpaid() { return new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.UNPAID,BigDecimal.TEN,null,null,null,NOW,null); }

    @Test
    void testCollectBuildsPaidSnapshot() {
        Payment original=unpaid();
        Payment value=original.collect(n("15"),7L,NOW);
        assertEquals(Payment.PaymentStatus.PAID,value.status());
        assertEquals(n("5.00"),value.changeGiven());
        assertEquals(n("15.00"),value.cashReceived());
        assertEquals(Payment.PaymentStatus.UNPAID,original.status());
    }

    @Test
    void testMoneyRejectsNull() {
        assertThrows(IllegalArgumentException.class,()->Payment.money(null));
    }

    @Test
    void testMoneyRejectsNegative() {
        assertThrows(IllegalArgumentException.class,()->Payment.money(n("-1")));
    }

    @Test
    void testMoneyRejectsExcessScale() {
        assertThrows(IllegalArgumentException.class,()->Payment.money(n("1.001")));
    }

    @Test
    void testMoneyRejectsTooLarge() {
        assertThrows(IllegalArgumentException.class,()->Payment.money(n("10000000000")));
    }

    @Test
    void testMoneyAcceptsBoundary() {
        assertEquals(n("9999999999.99"),Payment.money(n("9999999999.99")));
    }

    @Test
    void testChangeRejectsInsufficientCash() {
        assertThrows(IllegalArgumentException.class,()->unpaid().changeFor(BigDecimal.ONE));
    }

    @Test
    void testRejectsZeroId() {
        assertThrows(IllegalArgumentException.class,()->new Payment(0L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.PAID,BigDecimal.TEN,n("15"),n("5"),7L,NOW,NOW));
    }

    @Test
    void testRejectsNullOrder() {
        assertThrows(IllegalArgumentException.class,()->new Payment(1L,null,Payment.PaymentMethod.CASH,Payment.PaymentStatus.PAID,BigDecimal.TEN,n("15"),n("5"),7L,NOW,NOW));
    }

    @Test
    void testRejectsInsufficientCash() {
        assertThrows(IllegalArgumentException.class,()->new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.PAID,BigDecimal.TEN,BigDecimal.ONE,n("5"),7L,NOW,NOW));
    }

    @Test
    void testRejectsWrongChange() {
        assertThrows(IllegalArgumentException.class,()->new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.PAID,BigDecimal.TEN,n("15"),BigDecimal.ONE,7L,NOW,NOW));
    }

    @Test
    void testRejectsNullCollector() {
        assertThrows(IllegalArgumentException.class,()->new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.PAID,BigDecimal.TEN,n("15"),n("5"),null,NOW,NOW));
    }

    @Test
    void testRejectsNullPaidTime() {
        assertThrows(IllegalArgumentException.class,()->new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.PAID,BigDecimal.TEN,n("15"),n("5"),7L,NOW,null));
    }

    @Test
    void testRejectsEarlyPaidTime() {
        assertThrows(IllegalArgumentException.class,()->new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.PAID,BigDecimal.TEN,n("15"),n("5"),7L,NOW,NOW.minusSeconds(1)));
    }

    @Test
    void testUnpaidRejectsCash() {
        assertThrows(IllegalArgumentException.class,()->new Payment(null,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.UNPAID,BigDecimal.TEN,BigDecimal.ZERO,null,null,NOW,null));
    }

    @Test
    void testUnpaidRejectsChange() {
        assertThrows(IllegalArgumentException.class,()->new Payment(null,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.UNPAID,BigDecimal.TEN,null,BigDecimal.ZERO,null,NOW,null));
    }

    @Test
    void testUnpaidRejectsCollector() {
        assertThrows(IllegalArgumentException.class,()->new Payment(null,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.UNPAID,BigDecimal.TEN,null,null,7L,NOW,null));
    }

    @Test
    void testUnpaidRejectsPaidTime() {
        assertThrows(IllegalArgumentException.class,()->new Payment(null,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.UNPAID,BigDecimal.TEN,null,null,null,NOW,NOW));
    }

    @Test
    void testCannotCollectTwice() {
        Payment paid=unpaid().collect(BigDecimal.TEN,7L,NOW);
        assertThrows(IllegalArgumentException.class,()->paid.collect(BigDecimal.TEN,7L,NOW));
    }
}
