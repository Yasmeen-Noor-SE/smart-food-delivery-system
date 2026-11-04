package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RestaurantServiceTest {
    private RestaurantRepository restaurants;
    private UserRepository users;
    private FileStorageService storage;
    private RestaurantService service;
    private User manager;
    @BeforeEach
    void setUp() {
        restaurants=mock(RestaurantRepository.class);
        users=mock(UserRepository.class);
        storage=mock(FileStorageService.class);
        service=new RestaurantService(restaurants,users);
        manager=user(7L,User.Role.MANAGER,true);
    }
    private User user(Long id,User.Role role,boolean active) {
        return new User(id,"sam@example.test","unused","Sam","123456789",role,active,Instant.EPOCH);
    }
    private Restaurant restaurant(String name,RestaurantStatus status,String proof) {
        return new Restaurant(1L,7L,name,"Street","City",31,35,status,proof,null,false,5,new BigDecimal("10"),Instant.EPOCH);
    }

    @Test
    void testGetAvailableRestaurantsDelegates() throws Exception {
        List<Restaurant> expected=List.of(restaurant("Kitchen",RestaurantStatus.APPROVED,null));
        when(restaurants.findOpenRestaurants()).thenReturn(expected);
        assertSame(expected,service.getAvailableRestaurants());
    }

    @Test
    void testSearchTreatsNullAsAllRestaurants() throws Exception {
        List<Restaurant> expected=List.of(restaurant("Kitchen",RestaurantStatus.APPROVED,null));
        when(restaurants.findOpenRestaurants()).thenReturn(expected);
        assertSame(expected,service.searchAvailableRestaurants(null));
    }

    @Test
    void testSearchTreatsBlankAsAllRestaurants() throws Exception {
        List<Restaurant> expected=List.of(restaurant("Kitchen",RestaurantStatus.APPROVED,null));
        when(restaurants.findOpenRestaurants()).thenReturn(expected);
        assertSame(expected,service.searchAvailableRestaurants("  "));
    }

    @Test
    void testSearchNormalizesAndFiltersNames() throws Exception {
        Restaurant matching=restaurant("My Kitchen",RestaurantStatus.APPROVED,null);
        when(restaurants.findOpenRestaurants()).thenReturn(List.of(matching,restaurant(null,RestaurantStatus.APPROVED,null),restaurant("Cafe",RestaurantStatus.APPROVED,null)));
        assertEquals(List.of(matching),service.searchAvailableRestaurants(" KITCHEN "));
    }

    @Test
    void testGetManagerForRestaurantDelegates() throws Exception {
        when(users.findById(7L)).thenReturn(Optional.of(manager));
        assertEquals(Optional.of(manager),service.getManagerForRestaurant(restaurant("Kitchen",RestaurantStatus.PENDING,null)));
    }

    @Test
    void testGetRestaurantForManagerDelegates() throws Exception {
        Restaurant expected=restaurant("Kitchen",RestaurantStatus.PENDING,null);
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(expected));
        assertEquals(Optional.of(expected),service.getRestaurantForManager(7L));
    }

    @Test
    void testOpenRejectsNullManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.setRestaurantOpen(null,1L,true));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testOpenRejectsMissingIdManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.setRestaurantOpen(user(null,User.Role.MANAGER,true),1L,true));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testOpenRejectsInactiveManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.setRestaurantOpen(user(7L,User.Role.MANAGER,false),1L,true));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testOpenRejectsCustomerManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.setRestaurantOpen(user(7L,User.Role.CUSTOMER,true),1L,true));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testOpenRejectsNonpositiveManagerId() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.setRestaurantOpen(user(0L,User.Role.MANAGER,true),1L,true));
    }

    @Test
    void testOpenRejectsMissingRestaurant() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.setRestaurantOpen(manager,1L,true));
    }

    @Test
    void testOpenRejectsOwnership() throws Exception {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant("Kitchen",RestaurantStatus.APPROVED,null)));
        assertThrows(IllegalArgumentException.class,()->service.setRestaurantOpen(user(8L,User.Role.MANAGER,true),1L,true));
    }

    @Test
    void testOpenRejectsUnapproved() throws Exception {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant("Kitchen",RestaurantStatus.PENDING,null)));
        assertThrows(IllegalStateException.class,()->service.setRestaurantOpen(manager,1L,true));
    }

    @Test
    void testOpenUpdatesApprovedOwnedRestaurant() throws Exception {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant("Kitchen",RestaurantStatus.APPROVED,null)));
        service.setRestaurantOpen(manager,1L,true);
        verify(restaurants).setOpen(1L,true);
    }

    @Test
    void testApprovedHandlesApprovedRestaurant() throws Exception {
        Restaurant expected=restaurant("Kitchen",RestaurantStatus.APPROVED,null);
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(expected));
        assertSame(expected,service.approved(manager));
    }
    @Test
    void testApprovedHandlesPendingRestaurant() throws Exception {
        Restaurant expected=restaurant("Kitchen",RestaurantStatus.PENDING,null);
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(expected));
        assertThrows(IllegalStateException.class,()->service.approved(manager));
    }
    @Test
    void testApplicationRejectsMissingLink() throws Exception {
        assertThrows(IllegalStateException.class,()->service.application(manager));
    }
    @Test
    void testApplicationFacadeDelegatesToApplicationService() {
        RestaurantApplicationService applications = mock(RestaurantApplicationService.class);
        RestaurantService catalog = new RestaurantService(restaurants, users, applications);
        Restaurant expected = restaurant("Kitchen", RestaurantStatus.PENDING, "proof");
        when(applications.applyAsManager("e", "p", "n", "phone", "Kitchen", "Street", "City", 31, 35, "proof")).thenReturn(expected);

        assertSame(expected, catalog.applyAsManager("e", "p", "n", "phone", "Kitchen", "Street", "City", 31, 35, "proof"));
        catalog.validateApplication("e", "p", "n", "phone", "Kitchen", "Street", "City", 31, 35);
        verify(applications).validateApplication("e", "p", "n", "phone", "Kitchen", "Street", "City", 31, 35);
        catalog.approveApplication(1L);
        catalog.rejectApplication(1L);
        catalog.getPendingApplications();
        catalog.proofIsInUse("e", "proof");
        verify(applications).approveApplication(1L);
        verify(applications).rejectApplication(1L);
        verify(applications).getPendingApplications();
        verify(applications).proofIsInUse("e", "proof");
        catalog.apply("e", "p", "n", "phone", "Kitchen", "Street", "City", 31, 35, null, storage);
        verify(applications).apply("e", "p", "n", "phone", "Kitchen", "Street", "City", 31, 35, null, storage);
        assertThrows(IllegalArgumentException.class, () -> RestaurantService.validateProof(null));
    }

    @Test
    void testApplicationRejectsCustomerManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.application(user(7L,User.Role.CUSTOMER,true)));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testApplicationRejectsInactiveManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.application(user(7L,User.Role.MANAGER,false)));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testApplicationRejectsMissingIdManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.application(user(null,User.Role.MANAGER,true)));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testApplicationRejectsNullManager() throws Exception {
        assertThrows(IllegalArgumentException.class,()->service.application(null));
        verifyNoInteractions(restaurants);
    }
}
