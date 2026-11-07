package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.payment.Payment;
import com.example.smartfooddeliverysystem.model.order.Order;
import com.example.smartfooddeliverysystem.model.order.Order.OrderStatus;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.user.User.Role;
import com.example.smartfooddeliverysystem.repository.*;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentServiceTest {
    private static final Instant NOW=Instant.parse("2026-11-07T09:14:00+02:00");
    private PaymentRepository payments;
    private OrderRepository orders;
    private RestaurantRepository restaurants;
    private ApplicationTime time;
    private PaymentService service;
    private User manager,customer,admin;
    @BeforeEach
    void setUp() {
        payments=mock(PaymentRepository.class);
        orders=mock(OrderRepository.class);
        restaurants=mock(RestaurantRepository.class);
        time=new ApplicationTime(Clock.fixed(NOW,ZoneOffset.UTC),ZoneOffset.UTC);
        service=new PaymentService(payments,orders,restaurants,time);
        manager=user(7L,Role.MANAGER,true);
        customer=user(5L,Role.CUSTOMER,true);
        admin=user(8L,Role.ADMIN,true);
    }
    private User user(Long id,Role role,boolean active) { return new User(id,"sameera@example.test","unused","sameera","1234567",role,active,NOW); }
    private Restaurant restaurant(Long owner,RestaurantStatus status) { return new Restaurant(1L,owner,"falafel corner","aseera","nablus",0,0,status,null,null,true,5,BigDecimal.TEN,NOW); }
    private Payment payment() { return new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.UNPAID,BigDecimal.TEN,null,null,null,NOW.minusSeconds(60),null); }
    private void arrangeOrder(OrderStatus status,Long driver) {
        when(orders.findById(100L)).thenReturn(Optional.of(Order.create(100L,5L,1L,status,"aseera",0,0,BigDecimal.TEN,NOW,List.of(),driver)));
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(7L,RestaurantStatus.APPROVED)));
    }
    private void arrangeCollection() {
        arrangeOrder(OrderStatus.OUT_FOR_DELIVERY,9L);
        when(payments.findByOrderId(100L)).thenReturn(Optional.of(payment()));
    }
    private Payment collect() { return service.collectCashAndCompleteDelivery(manager,100L,new BigDecimal("15.00"),true); }

    @Test
    void testGetForOrderAllowsAdmin() {
        arrangeOrder(OrderStatus.PENDING,null);
        Payment expected=payment();
        when(payments.findByOrderId(100L)).thenReturn(Optional.of(expected));
        assertEquals(Optional.of(expected),service.getForOrder(admin,100L));
    }

    @Test
    void testGetForOrderAllowsCustomer() {
        arrangeOrder(OrderStatus.PENDING,null);
        Payment expected=payment();
        when(payments.findByOrderId(100L)).thenReturn(Optional.of(expected));
        assertEquals(Optional.of(expected),service.getForOrder(customer,100L));
    }

    @Test
    void testGetForOrderAllowsManager() {
        arrangeOrder(OrderStatus.PENDING,null);
        Payment expected=payment();
        when(payments.findByOrderId(100L)).thenReturn(Optional.of(expected));
        assertEquals(Optional.of(expected),service.getForOrder(manager,100L));
    }

    @Test
    void testGetForOrderRejectsAnotherCustomer() {
        arrangeOrder(OrderStatus.PENDING,null);
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(user(99L,Role.CUSTOMER,true),100L));
        verifyNoInteractions(payments);
    }

    @Test
    void testGetForOrderRejectsNullAccount() {
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(null,100L));
        verifyNoInteractions(orders,payments);
    }

    @Test
    void testGetForOrderRejectsMissingIdAccount() {
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(user(null,Role.CUSTOMER,true),100L));
        verifyNoInteractions(orders,payments);
    }

    @Test
    void testGetForOrderRejectsInactiveAccount() {
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(user(5L,Role.CUSTOMER,false),100L));
        verifyNoInteractions(orders,payments);
    }

    @Test
    void testGetForOrderRejectsNullOrderId() {
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(customer,null));
    }

    @Test
    void testGetForOrderRejectsZeroOrderId() {
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(customer,0L));
    }

    @Test
    void testGetForOrderRejectsMissingOrder() {
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(customer,100L));
    }

    @Test
    void testGetCustomerPaymentsDelegates() {
        List<Payment> expected=List.of(payment());
        when(payments.findByCustomerId(5L)).thenReturn(expected);
        assertSame(expected,service.getCustomerPayments(customer));
    }

    @Test
    void testGetCustomerPaymentsRejectsManager() {
        assertThrows(IllegalArgumentException.class,()->service.getCustomerPayments(manager));
    }

    @Test
    void testGetManagerPaymentsDelegates() {
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(restaurant(7L,RestaurantStatus.APPROVED)));
        List<Payment> expected=List.of(payment());
        when(payments.findByRestaurantId(1L)).thenReturn(expected);
        assertSame(expected,service.getManagerPayments(manager));
    }

    @Test
    void testGetManagerPaymentsRejectsCustomer() {
        assertThrows(IllegalArgumentException.class,()->service.getManagerPayments(customer));
    }

    @Test
    void testGetManagerPaymentsRejectsMissingRestaurant() {
        assertThrows(IllegalArgumentException.class,()->service.getManagerPayments(manager));
    }

    @Test
    void testGetManagerPaymentsRejectsUnapprovedRestaurant() {
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(restaurant(7L,RestaurantStatus.PENDING)));
        assertThrows(IllegalArgumentException.class,()->service.getManagerPayments(manager));
    }

    @Test
    void testGetForOrderRejectsManagerMissingRestaurant() {
        arrangeOrder(OrderStatus.PENDING,null);
        when(restaurants.findById(1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(manager,100L));
        verifyNoInteractions(payments);
    }

    @Test
    void testGetForOrderRejectsManagerWrongOwner() {
        arrangeOrder(OrderStatus.PENDING,null);
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(99L,RestaurantStatus.APPROVED)));
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(manager,100L));
        verifyNoInteractions(payments);
    }

    @Test
    void testGetForOrderRejectsManagerUnapproved() {
        arrangeOrder(OrderStatus.PENDING,null);
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(7L,RestaurantStatus.PENDING)));
        assertThrows(IllegalArgumentException.class,()->service.getForOrder(manager,100L));
        verifyNoInteractions(payments);
    }

    @Test
    void testCollectReturnsRepositoryResult() {
        arrangeCollection();
        Payment paid=payment().collect(new BigDecimal("15.00"),7L,NOW);
        when(payments.collectCashAndCompleteDelivery(100L,7L,new BigDecimal("15.00"))).thenReturn(paid);
        assertSame(paid,collect());
        verify(payments).collectCashAndCompleteDelivery(100L,7L,new BigDecimal("15.00"));
    }

    @Test
    void testCollectRequiresConfirmation() {
        assertThrows(IllegalArgumentException.class,()->service.collectCashAndCompleteDelivery(manager,100L,BigDecimal.TEN,false));
        verifyNoInteractions(orders,payments);
    }

    @Test
    void testCollectRejectsNullCash() {
        assertThrows(IllegalArgumentException.class,()->service.collectCashAndCompleteDelivery(manager,100L,null,true));
        verifyNoInteractions(orders,payments);
    }

    @Test
    void testCollectRejectsNegativeCash() {
        assertThrows(IllegalArgumentException.class,()->service.collectCashAndCompleteDelivery(manager,100L,new BigDecimal("-1"),true));
        verifyNoInteractions(orders,payments);
    }

    @Test
    void testCollectRejectsExcessDecimalsCash() {
        assertThrows(IllegalArgumentException.class,()->service.collectCashAndCompleteDelivery(manager,100L,new BigDecimal("10.001"),true));
        verifyNoInteractions(orders,payments);
    }

    @Test
    void testCollectRejectsWrongStatus() {
        arrangeOrder(OrderStatus.READY,9L);
        assertThrows(IllegalArgumentException.class,()->collect());
        verifyNoInteractions(payments);
    }

    @Test
    void testCollectRejectsMissingDriver() {
        arrangeOrder(OrderStatus.OUT_FOR_DELIVERY,null);
        assertThrows(IllegalArgumentException.class,()->collect());
        verifyNoInteractions(payments);
    }

    @Test
    void testCollectRejectsMissingPayment() {
        arrangeOrder(OrderStatus.OUT_FOR_DELIVERY,9L);
        assertThrows(IllegalArgumentException.class,()->collect());
    }

    @Test
    void testCollectRejectsAmountMismatch() {
        arrangeCollection();
        Payment mismatch=new Payment(1L,100L,Payment.PaymentMethod.CASH,Payment.PaymentStatus.UNPAID,BigDecimal.ONE,null,null,null,NOW,null);
        when(payments.findByOrderId(100L)).thenReturn(Optional.of(mismatch));
        assertThrows(IllegalArgumentException.class,()->collect());
        verify(payments,never()).collectCashAndCompleteDelivery(anyLong(),anyLong(),any());
    }

    @Test
    void testCollectRejectsInsufficientCash() {
        arrangeCollection();
        assertThrows(IllegalArgumentException.class,()->service.collectCashAndCompleteDelivery(manager,100L,BigDecimal.ONE,true));
        verify(payments,never()).collectCashAndCompleteDelivery(anyLong(),anyLong(),any());
    }

    @Test
    void testCollectRejectsAlreadyPaidPayment() {
        arrangeCollection();
        when(payments.findByOrderId(100L)).thenReturn(Optional.of(payment().collect(new BigDecimal("15.00"),7L,NOW)));
        assertThrows(IllegalArgumentException.class,()->collect());
    }

    @Test
    void testCollectTranslatesConcurrentModification() {
        arrangeCollection();
        var failure=new ConcurrentModificationException("Payment changed");
        when(payments.collectCashAndCompleteDelivery(anyLong(),anyLong(),any())).thenThrow(failure);
        var error=assertThrows(IllegalArgumentException.class,()->collect());
        assertSame(failure,error.getCause());
        assertEquals("Payment changed",error.getMessage());
    }

    @Test
    void testCollectPropagatesDatabaseFailure() {
        arrangeCollection();
        var failure=new IllegalStateException("Database unavailable");
        when(payments.collectCashAndCompleteDelivery(anyLong(),anyLong(),any())).thenThrow(failure);
        assertSame(failure,assertThrows(IllegalStateException.class,()->collect()));
    }

}
