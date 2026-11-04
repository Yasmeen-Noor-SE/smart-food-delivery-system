package com.example.smartfooddeliverysystem.service;

import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.repository.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PromotionServiceTest {
    private static final Instant NOW=Instant.parse("2026-11-01T12:00:00Z");

    private User customer=new User(5L,"manal@example.test","hash","Manal","1234567",User.Role.CUSTOMER,true,NOW);
    private User manager=new User(7L,"manal@example.test","hash","Manal","1234567",User.Role.MANAGER,true,NOW);
    private ApplicationTime time=new ApplicationTime(Clock.fixed(NOW,ZoneOffset.UTC),ZoneOffset.UTC);
    private PromotionRepository promotions=mock(PromotionRepository.class);
    private RestaurantRepository restaurants=mock(RestaurantRepository.class);
    private PromotionService service=new PromotionService(promotions,restaurants,time);
    private Promotion promotion(Long restaurant,boolean active,LocalDate expiry) { return new Promotion(1L,restaurant,"SAVE",BigDecimal.TEN,BigDecimal.TEN,null,expiry,active,4); }
    @BeforeEach void owner() { when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(new Restaurant(2L,7L,"YumYum","Street","City",0,0,Restaurant.RestaurantStatus.APPROVED,null,null,true,5,BigDecimal.TEN,NOW))); }

    @Test
    void testDelegatesListAndSave() throws Exception {
        Promotion p=promotion(2L,true,time.today());
        when(promotions.save(p,7L)).thenReturn(p);
        assertSame(p,service.save(manager,p));
        service.list(manager);
        verify(promotions).findByRestaurant(2L);
        assertEquals(time.today(),service.today());
    }

    @Test
    void testRejectsNullManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.restaurantId(null));
    }

    @Test
    void testRejectsMissingIdManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.restaurantId(new User(null,"e","h","n","p",User.Role.MANAGER,true,NOW)));
    }

    @Test
    void testRejectsInactiveManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.restaurantId(new User(7L,"e","h","n","p",User.Role.MANAGER,false,NOW)));
    }

    @Test
    void testRejectsWrongRoleManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.restaurantId(customer));
    }

    @Test
    void testRejectsWrongOwner() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.save(manager,promotion(3L,true,time.today())));
    }

    @Test
    void testRejectsExpiredSave() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.save(manager,promotion(2L,true,time.today().minusDays(1))));
    }

    @Test
    void testRejectsWrongOwnerToggle() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.setActive(manager,promotion(3L,true,time.today()),false));
    }

    @Test
    void testRejectsExpiredActivation() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.setActive(manager,promotion(2L,false,time.today().minusDays(1)),true));
    }

    @Test
    void testAllowsDeactivatingExpiredPromotion() throws Exception {
        service.setActive(manager,promotion(2L,true,time.today().minusDays(1)),false);
        verify(promotions).save(argThat(p->!p.active()),eq(7L));
        service.setActive(manager,promotion(2L,false,time.today()),true);
    }

    @Test
    void testRedeemValid() throws Exception {
        Promotion p=promotion(2L,true,time.today());
        when(promotions.findByCode("SAVE")).thenReturn(Optional.of(p));
        assertSame(p,service.redeem(" save ",2L,BigDecimal.TEN));
    }

    @Test
    void testRedeemWrongRestaurant() throws Exception {
        Promotion p=promotion(3L,true,time.today());
        when(promotions.findByCode("SAVE")).thenReturn(Optional.of(p));
        assertThrows(IllegalArgumentException.class,()->service.redeem("SAVE",2L,BigDecimal.TEN));
    }

    @Test
    void testRedeemInactive() throws Exception {
        Promotion p=promotion(2L,false,time.today());
        when(promotions.findByCode("SAVE")).thenReturn(Optional.of(p));
        assertThrows(IllegalArgumentException.class,()->service.redeem("SAVE",2L,BigDecimal.TEN));
    }

    @Test
    void testRedeemExpired() throws Exception {
        Promotion p=promotion(2L,true,time.today().minusDays(1));
        when(promotions.findByCode("SAVE")).thenReturn(Optional.of(p));
        assertThrows(IllegalArgumentException.class,()->service.redeem("SAVE",2L,BigDecimal.TEN));
    }

    @Test
    void testRedeemBelowMinimum() throws Exception {
        Promotion p=promotion(2L,true,time.today());
        when(promotions.findByCode("SAVE")).thenReturn(Optional.of(p));
        assertThrows(IllegalArgumentException.class,()->service.redeem("SAVE",2L,BigDecimal.ONE));
    }

    @Test
    void testRedeemRejectsMissingCode() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.redeem("MISSING",2L,BigDecimal.TEN));
    }
}
