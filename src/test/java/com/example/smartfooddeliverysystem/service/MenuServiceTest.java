package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.User;
import com.example.smartfooddeliverysystem.repository.MenuItemRepository;
import com.example.smartfooddeliverysystem.repository.RestaurantRepository;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import java.io.File;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MenuServiceTest {
    private MenuItemRepository items;
    private RestaurantRepository restaurants;
    private FileStorageService storage;
    private MenuService service;
    private User manager;
    @BeforeEach
    void setUp() {
        items=mock(MenuItemRepository.class);
        restaurants=mock(RestaurantRepository.class);
        storage=mock(FileStorageService.class);
        service=new MenuService(items,storage,restaurants);
        manager=user(7L,User.Role.MANAGER,true);
    }
    private User user(Long id,User.Role role,boolean active) {
        return new User(id,"lamees@example.test","unused","Lamees","1234567",role,active,Instant.EPOCH);
    }
    private Restaurant restaurant(Long owner,RestaurantStatus status,boolean open) {
        return new Restaurant(1L,owner,"Yummy","Street","City",0,0,status,null,null,open,5,BigDecimal.TEN,Instant.EPOCH);
    }
    private MenuItem item(boolean active,boolean available,String image) {
        return new MenuItem(10L,1L,"Kufta","Description",BigDecimal.TEN,image,available,active,Instant.EPOCH);
    }
    private void arrangeOwner() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(7L,RestaurantStatus.APPROVED,true)));
    }
    private void arrangeItem(String image) {
        arrangeOwner();
        when(items.findById(10L)).thenReturn(Optional.of(item(true,false,image)));
    }
    private MenuItem add(String name,BigDecimal price,File image) {
        return service.addMenuItem(manager,1L,name,"Description",price,image);
    }
    private void edit(File image) {
        service.updateMenuItem(manager,10L," Updated ","New description",new BigDecimal("12.50"),image);
    }

    @Test
    void testGetManagerMenuReturnsRepositoryResult() {
        arrangeOwner();
        List<MenuItem> expected=List.of(item(true,true,null));
        when(items.findByRestaurantId(1L)).thenReturn(expected);
        assertSame(expected,service.getMenuForRestaurant(manager,1L));
    }

    @Test
    void testGetAvailableMenuFiltersInactiveAndUnavailableItems() {
        arrangeOwner();
        MenuItem valid=item(true,true,null);
        when(items.findAvailableByRestaurantId(1L)).thenReturn(List.of(valid,item(false,true,null),item(true,false,null)));
        assertEquals(List.of(valid),service.getAvailableMenuForRestaurant(1L));
    }

    @Test
    void testGetAvailableMenuRejectsMissingRestaurant() {
        assertThrows(IllegalStateException.class,()->service.getAvailableMenuForRestaurant(1L));
        verifyNoInteractions(items);
    }

    @Test
    void testGetAvailableMenuRejectsUnapproved() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(7L,RestaurantStatus.PENDING,true)));
        assertThrows(IllegalStateException.class,()->service.getAvailableMenuForRestaurant(1L));
        verifyNoInteractions(items);
    }

    @Test
    void testGetAvailableMenuRejectsClosed() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(7L,RestaurantStatus.APPROVED,false)));
        assertThrows(IllegalStateException.class,()->service.getAvailableMenuForRestaurant(1L));
        verifyNoInteractions(items);
    }

    @Test
    void testManagerMenuRejectsNullManager() {
        assertThrows(IllegalArgumentException.class,()->service.getMenuForRestaurant(null,1L));
        verifyNoInteractions(items);
    }

    @Test
    void testManagerMenuRejectsInactiveManager() {
        assertThrows(IllegalArgumentException.class,()->service.getMenuForRestaurant(user(7L,User.Role.MANAGER,false),1L));
        verifyNoInteractions(items);
    }

    @Test
    void testManagerMenuRejectsCustomerManager() {
        assertThrows(IllegalArgumentException.class,()->service.getMenuForRestaurant(user(7L,User.Role.CUSTOMER,true),1L));
        verifyNoInteractions(items);
    }

    @Test
    void testManagerMenuRejectsMissingRestaurant() {
        assertThrows(IllegalStateException.class,()->service.getMenuForRestaurant(manager,1L));
    }

    @Test
    void testManagerMenuRejectsAnotherOwner() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(8L,RestaurantStatus.APPROVED,true)));
        assertThrows(IllegalArgumentException.class,()->service.getMenuForRestaurant(manager,1L));
    }

    @Test
    void testManagerMenuRejectsUnapproved() {
        when(restaurants.findById(1L)).thenReturn(Optional.of(restaurant(7L,RestaurantStatus.PENDING,true)));
        assertThrows(IllegalStateException.class,()->service.getMenuForRestaurant(manager,1L));
    }

    @Test
    void testAddNormalizesNameAndSetsDefaults() {
        arrangeOwner();
        when(items.save(any())).thenAnswer(call->call.getArgument(0));
        MenuItem result=add(" Kufta ",BigDecimal.TEN,null);
        assertEquals("Kufta",result.getName());
        assertEquals(1L,result.getRestaurantId());
        assertEquals("Description",result.getDescription());
        assertEquals(BigDecimal.TEN,result.getPrice());
        assertTrue(result.isAvailable());
        assertTrue(result.isActive());
        assertNull(result.getId());
        assertNull(result.getCreatedAt());
        assertNull(result.getImageUrl());
        verifyNoInteractions(storage);
    }

    @Test
    void testAddUploadsImageAndHonorsAvailability() {
        arrangeOwner();
        File image=new File("kufta.png");
        when(storage.uploadFile(eq(image),anyString())).thenReturn("new-photo");
        when(items.save(any())).thenAnswer(call->call.getArgument(0));
        MenuItem result=service.addMenuItem(manager,1L,"Kufta","Description",BigDecimal.TEN,image,false);
        assertFalse(result.isAvailable());
        assertEquals("new-photo",result.getImageUrl());
        verify(storage).uploadFile(eq(image),matches("menu-items/[0-9a-f-]+-kufta.png"));
    }

    @Test
    void testAddRejectsBlankName() {
        assertThrows(IllegalArgumentException.class,()->add(" ",BigDecimal.TEN,null));
        verifyNoInteractions(items,storage);
    }

    @Test
    void testAddRejectsOverlongName() {
        assertThrows(IllegalArgumentException.class,()->add("x".repeat(256),BigDecimal.TEN,null));
        verifyNoInteractions(items,storage);
    }

    @Test
    void testAddRejectsZeroPrice() {
        assertThrows(IllegalArgumentException.class,()->add("Kufta",BigDecimal.ZERO,null));
        verifyNoInteractions(items,storage);
    }

    @Test
    void testAddRejectsExtraDecimals() {
        assertThrows(IllegalArgumentException.class,()->add("Kufta",new BigDecimal("1.001"),null));
        verifyNoInteractions(items,storage);
    }

    @Test
    void testAddRejectsExcessivePrice() {
        assertThrows(IllegalArgumentException.class,()->add("Maqloba",new BigDecimal("100000000"),null));
        verifyNoInteractions(items,storage);
    }

    @Test
    void testUpdatePreservesImageAvailabilityAndIdentity() {
        arrangeItem("old-photo");
        edit(null);
        ArgumentCaptor<MenuItem> changed=ArgumentCaptor.forClass(MenuItem.class);
        verify(items).update(changed.capture());
        assertEquals("Updated",changed.getValue().getName());
        assertEquals("New description",changed.getValue().getDescription());
        assertEquals(new BigDecimal("12.50"),changed.getValue().getPrice());
        assertEquals("old-photo",changed.getValue().getImageUrl());
        assertFalse(changed.getValue().isAvailable());
        assertEquals(10L,changed.getValue().getId());
        assertEquals(Instant.EPOCH,changed.getValue().getCreatedAt());
        verifyNoInteractions(storage);
    }

    @Test
    void testUpdateCanExplicitlyChangeAvailability() {
        arrangeItem(null);
        service.updateMenuItem(manager,10L,"Kufta","Description",BigDecimal.TEN,null,true);
        ArgumentCaptor<MenuItem> changed=ArgumentCaptor.forClass(MenuItem.class);
        verify(items).update(changed.capture());
        assertTrue(changed.getValue().isAvailable());
    }

    @Test
    void testUpdateHandlesReplacedPhoto() {
        arrangeItem("old-photo");
        when(storage.uploadFile(any(),anyString())).thenReturn("new-photo");
        when(storage.deleteFile(anyString())).thenReturn(true);
        edit(new File("photo.png"));
        verify(storage).deleteFile("old-photo");
    }

    @Test
    void testUpdateHandlesUnchangedPhoto() {
        arrangeItem("old-photo");
        when(storage.uploadFile(any(),anyString())).thenReturn("old-photo");
        when(storage.deleteFile(anyString())).thenReturn(true);
        edit(new File("photo.png"));
        verify(storage,never()).deleteFile(any());
    }

    @Test
    void testFailedAddCleanupHandlesUnused() {
        arrangeOwner();
        when(storage.uploadFile(any(),anyString())).thenReturn("new-photo");
        RuntimeException failure=new IllegalStateException("Save failed");
        when(items.save(any())).thenThrow(failure);
        when(items.isImageInUse("new-photo")).thenReturn(false);
        when(storage.deleteFile("new-photo")).thenReturn(true);
        assertSame(failure,assertThrows(IllegalStateException.class,()->add("Kufta",BigDecimal.TEN,new File("photo.png"))));
        verify(storage).deleteFile("new-photo");
    }

    @Test
    void testFailedAddCleanupHandlesDeleteFails() {
        arrangeOwner();
        when(storage.uploadFile(any(),anyString())).thenReturn("new-photo");
        RuntimeException failure=new IllegalStateException("Save failed");
        when(items.save(any())).thenThrow(failure);
        when(items.isImageInUse("new-photo")).thenReturn(false);
        when(storage.deleteFile("new-photo")).thenReturn(false);
        assertSame(failure,assertThrows(IllegalStateException.class,()->add("Kufta",BigDecimal.TEN,new File("photo.png"))));
        verify(storage).deleteFile("new-photo");
    }

    @Test
    void testFailedAddCleanupHandlesReferenced() {
        arrangeOwner();
        when(storage.uploadFile(any(),anyString())).thenReturn("new-photo");
        RuntimeException failure=new IllegalStateException("Save failed");
        when(items.save(any())).thenThrow(failure);
        when(items.isImageInUse("new-photo")).thenReturn(true);
        when(storage.deleteFile("new-photo")).thenReturn(false);
        assertSame(failure,assertThrows(IllegalStateException.class,()->add("Kufta",BigDecimal.TEN,new File("photo.png"))));
        verify(storage,never()).deleteFile(any());
    }

    @Test
    void testFailedAddCleanupHandlesCheckFails() {
        arrangeOwner();
        when(storage.uploadFile(any(),anyString())).thenReturn("new-photo");
        RuntimeException failure=new IllegalStateException("Save failed");
        when(items.save(any())).thenThrow(failure);
        when(items.isImageInUse("new-photo")).thenThrow(new IllegalStateException("Check failed"));
        assertSame(failure,assertThrows(IllegalStateException.class,()->add("Kufta",BigDecimal.TEN,new File("photo.png"))));
        verify(storage,never()).deleteFile(any());
    }

    @Test
    void testFailedUpdateHandlesWithNewImage() {
        arrangeItem("old-photo");
        when(storage.uploadFile(any(),anyString())).thenReturn("new-photo");
        RuntimeException failure=new IllegalStateException("Update failed");
        doThrow(failure).when(items).update(any());
        assertSame(failure,assertThrows(IllegalStateException.class,()->edit(new File("photo.png"))));
        verify(storage,never()).deleteFile("old-photo");
        verify(items).isImageInUse("new-photo");
    }

    @Test
    void testFailedUpdateHandlesWithoutNewImage() {
        arrangeItem("old-photo");
        when(storage.uploadFile(any(),anyString())).thenReturn("new-photo");
        RuntimeException failure=new IllegalStateException("Update failed");
        doThrow(failure).when(items).update(any());
        assertSame(failure,assertThrows(IllegalStateException.class,()->edit(null)));
        verify(storage,never()).deleteFile("old-photo");
        verifyNoInteractions(storage);
    }

    @Test
    void testDeleteRejectsMissingItem() {
        assertThrows(IllegalArgumentException.class,()->service.deleteMenuItem(manager,10L));
        verify(items,never()).softDelete(anyLong());
    }

    @Test
    void testDeleteRejectsInactiveItem() {
        when(items.findById(10L)).thenReturn(Optional.of(item(false,true,null)));
        assertThrows(IllegalArgumentException.class,()->service.deleteMenuItem(manager,10L));
        verify(items,never()).softDelete(anyLong());
    }

    @Test
    void testDeleteDelegatesAfterOwnershipCheck() {
        arrangeItem(null);
        service.deleteMenuItem(manager,10L);
        verify(items).softDelete(10L);
    }

    @Test
    void testSetAvailabilityDelegatesAfterOwnershipCheck() {
        arrangeItem(null);
        service.setItemAvailability(manager,10L,true);
        verify(items).setAvailable(10L,true);
    }

    @Test
    void testUploadFailurePreventsSaving() {
        arrangeOwner();
        RuntimeException failure=new IllegalStateException("Upload failed");
        when(storage.uploadFile(any(),anyString())).thenThrow(failure);
        assertSame(failure,assertThrows(IllegalStateException.class,()->add("Kufta",BigDecimal.TEN,new File("photo.png"))));
        verify(items,never()).save(any());
    }

}
