package com.example.smartfooddeliverysystem.service;

import com.example.smartfooddeliverysystem.model.restaurant.Restaurant;
import com.example.smartfooddeliverysystem.model.restaurant.Restaurant.RestaurantStatus;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.*;
import com.example.smartfooddeliverysystem.repository.storage.FileStorageService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mindrot.jbcrypt.BCrypt;
import java.io.*;
import java.nio.file.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RestaurantApplicationServiceTest {
    @TempDir Path directory;
    private RestaurantRepository restaurants;
    private UserRepository users;
    private FileStorageService storage;
    private RestaurantApplicationService service;
    private User manager;
    @BeforeEach
    void setUp() {
        restaurants=mock(RestaurantRepository.class);
        users=mock(UserRepository.class);
        storage=mock(FileStorageService.class);
        service=new RestaurantApplicationService(restaurants,users);
        manager=user(7L,User.Role.MANAGER,true);
    }
    private User user(Long id,User.Role role,boolean active) {
        return new User(id,"dreams@example.test","unused","Ahlam","123456789",role,active,Instant.EPOCH);
    }
    private Restaurant restaurant(String name,RestaurantStatus status,String proof) {
        return new Restaurant(1L,7L,name,"Street","City",31,35,status,proof,null,false,5,new BigDecimal("10"),Instant.EPOCH);
    }
    private void validate(double lat,double lng) {
        service.validateApplication("dreams@example.test","Password123!","Ahlam","123456789","Kitchen","Street","City",lat,lng);
    }
    private Restaurant submit(String proof) {
        return service.applyAsManager(" DREAMS@example.test ","Password123!","Ahlam","123456789"," Kitchen "," Street "," City ",31,35,proof);
    }
    private File pdf() throws IOException {
        Path path=directory.resolve("proof.PDF");
        Files.writeString(path,"%PDF-1.7 test proof");
        return path.toFile();
    }
    private Restaurant apply(File file) {
        return service.apply("dreams@example.test","Password123!","Ahlam","123456789","Kitchen","Street","City",31,35,file,storage);
    }

    @Test
    void testApplicationNormalizesFieldsAndHashesPassword() throws Exception {
        Restaurant saved=restaurant("Kitchen",RestaurantStatus.PENDING,"proof");
        when(restaurants.applyAsManager(any(),any())).thenReturn(saved);
        assertSame(saved,submit("proof"));
        ArgumentCaptor<Manager> account=ArgumentCaptor.forClass(Manager.class);
        ArgumentCaptor<Restaurant> application=ArgumentCaptor.forClass(Restaurant.class);
        verify(restaurants).applyAsManager(account.capture(),application.capture());
        assertEquals("dreams@example.test",account.getValue().getEmail());
        assertEquals("Ahlam",account.getValue().getFullName());
        assertTrue(BCrypt.checkpw("Password123!",account.getValue().getPasswordHash()));
        assertEquals("Kitchen",application.getValue().getName());
        assertEquals("Street",application.getValue().getStreet());
        assertEquals("City",application.getValue().getCity());
        assertEquals(RestaurantStatus.PENDING,application.getValue().getStatus());
        assertFalse(application.getValue().isOpen());
        assertEquals(5,application.getValue().getDeliveryZoneRadiusKm());
        assertEquals(new BigDecimal("10.00"),application.getValue().getMinimumOrderValue());
    }

    @Test
    void testApplicationRejectsNullProofUrl() throws Exception {
        assertThrows(IllegalArgumentException.class,()->submit(null));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testApplicationRejectsBlankProofUrl() throws Exception {
        assertThrows(IllegalArgumentException.class,()->submit(" "));
        verifyNoInteractions(restaurants);
    }

    @Test
    void testValidateRejectsNanLatitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->validate(Double.NaN,0));
        verifyNoInteractions(users,restaurants);
    }

    @Test
    void testValidateRejectsNanLongitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->validate(0,Double.NaN));
        verifyNoInteractions(users,restaurants);
    }

    @Test
    void testValidateRejectsLowLatitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->validate(-90.1,0));
        verifyNoInteractions(users,restaurants);
    }

    @Test
    void testValidateRejectsHighLatitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->validate(90.1,0));
        verifyNoInteractions(users,restaurants);
    }

    @Test
    void testValidateRejectsLowLongitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->validate(0,-180.1));
        verifyNoInteractions(users,restaurants);
    }

    @Test
    void testValidateRejectsHighLongitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->validate(0,180.1));
        verifyNoInteractions(users,restaurants);
    }

    @Test
    void testValidateAcceptsCoordinateBoundaries() throws Exception {
        assertDoesNotThrow(()->validate(-90,180));
        assertDoesNotThrow(()->validate(90,-180));
    }

    @Test
    void testValidateRejectsExistingAccount() throws Exception {
        when(users.findByEmail("dreams@example.test")).thenReturn(Optional.of(manager));
        assertThrows(SecurityException.class,()->validate(31,35));
    }

    @Test
    void testProofInUseHandlesMissingAccount() throws Exception {

        assertEquals(false,service.proofIsInUse("dreams@example.test","url"));
    }

    @Test
    void testProofInUseHandlesMissingRestaurant() throws Exception {
        when(users.findByEmail("dreams@example.test")).thenReturn(Optional.of(manager));
        assertEquals(false,service.proofIsInUse("dreams@example.test","url"));
    }

    @Test
    void testProofInUseHandlesMatchingProof() throws Exception {
        when(users.findByEmail("dreams@example.test")).thenReturn(Optional.of(manager));
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(restaurant("Kitchen",RestaurantStatus.PENDING,"url")));
        assertEquals(true,service.proofIsInUse("dreams@example.test","url"));
    }

    @Test
    void testProofInUseHandlesDifferentProof() throws Exception {
        when(users.findByEmail("dreams@example.test")).thenReturn(Optional.of(manager));
        when(restaurants.findByManagerId(7L)).thenReturn(Optional.of(restaurant("Kitchen",RestaurantStatus.PENDING,"other")));
        assertEquals(false,service.proofIsInUse("dreams@example.test","url"));
    }

    @Test
    void testApproveApplicationUpdatesStatus() throws Exception {
        service.approveApplication(1L);
        verify(restaurants).updateStatus(1L,RestaurantStatus.APPROVED);
    }

    @Test
    void testRejectApplicationUpdatesStatus() throws Exception {
        service.rejectApplication(1L);
        verify(restaurants).updateStatus(1L,RestaurantStatus.REJECTED);
    }

    @Test
    void testGetPendingApplicationsDelegates() throws Exception {
        List<Restaurant> expected=List.of();
        when(restaurants.findByStatus(RestaurantStatus.PENDING)).thenReturn(expected);
        assertSame(expected,service.getPendingApplications());
    }

    @Test
    void testApplyUploadsProofAndReturnsApplication() throws Exception {
        Restaurant saved=restaurant("Kitchen",RestaurantStatus.PENDING,"url");
        when(storage.uploadFile(any(),anyString())).thenReturn("url");
        when(restaurants.applyAsManager(any(),any())).thenReturn(saved);
        File file=pdf();
        assertSame(saved,apply(file));
        verify(storage).uploadFile(eq(file),matches("proofs/[0-9a-f-]+\\.pdf"));
        verify(storage,never()).deleteFile(any());
    }

    @Test
    void testApplyHandlesIoUploadFailure() throws Exception {
        RuntimeException failure=new UncheckedIOException(new IOException("offline"));
        when(storage.uploadFile(any(),anyString())).thenThrow(failure);
        File file=pdf();
        var error=assertThrows(UncheckedIOException.class,()->apply(file));
        assertSame(failure,error);
        verifyNoInteractions(restaurants);
    }

    @Test
    void testApplyHandlesRuntimeUploadFailure() throws Exception {
        RuntimeException failure=new IllegalStateException("offline");
        when(storage.uploadFile(any(),anyString())).thenThrow(failure);
        File file=pdf();
        var error=assertThrows(UncheckedIOException.class,()->apply(file));
        assertSame(failure,error.getCause().getCause());
        verifyNoInteractions(restaurants);
    }

    @Test
    void testApplyPreservesSubmissionFailureWhenCleanupSuccessful() throws Exception {
        when(storage.uploadFile(any(),anyString())).thenReturn("url");
        RuntimeException failure=new IllegalStateException("Save failed");
        when(restaurants.applyAsManager(any(),any())).thenThrow(failure);
        when(storage.deleteFile("url")).thenReturn(true);
        File file=pdf();
        assertSame(failure,assertThrows(IllegalStateException.class,()->apply(file)));
        verify(storage).deleteFile("url");
    }

    @Test
    void testApplyPreservesSubmissionFailureWhenCleanupThrows() throws Exception {
        when(storage.uploadFile(any(),anyString())).thenReturn("url");
        RuntimeException failure=new IllegalStateException("Save failed");
        when(restaurants.applyAsManager(any(),any())).thenThrow(failure);
        when(storage.deleteFile("url")).thenThrow(new IllegalStateException("cleanup"));
        File file=pdf();
        assertSame(failure,assertThrows(IllegalStateException.class,()->apply(file)));
        verify(storage).deleteFile("url");
    }

    @Test
    void testApplyKeepsProofAlreadyLinkedToAccount() throws Exception {
        service=spy(service);
        doReturn(true).when(service).proofIsInUse("dreams@example.test","url");
        when(storage.uploadFile(any(),anyString())).thenReturn("url");
        RuntimeException failure=new IllegalStateException("Submission uncertain");
        when(restaurants.applyAsManager(any(),any())).thenThrow(failure);
        File file=pdf();
        assertSame(failure,assertThrows(IllegalStateException.class,()->apply(file)));
        verify(storage,never()).deleteFile(any());
    }

}

