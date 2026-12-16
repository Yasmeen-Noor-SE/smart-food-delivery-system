package com.example.smartfooddeliverysystem.service;
import com.example.smartfooddeliverysystem.model.user.*;
import com.example.smartfooddeliverysystem.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.mindrot.jbcrypt.BCrypt;
import java.time.Instant;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private static final String PASSWORD="Password123!";
    private static final String HASH=BCrypt.hashpw(PASSWORD,BCrypt.gensalt(4));
    private UserRepository users;
    private AuthService service;
    @BeforeEach void setUp() { users=mock(UserRepository.class); service=new AuthService(users); }
    private User user(boolean active) { return new Customer(7L,"sam@example.test",HASH,"Sam","1234567",active,Instant.EPOCH,"Street"); }
    private User signup() { return service.signUpCustomer(" SAM@example.test ",PASSWORD," Sam "," 1234567 ","Street"); }

    @Test
    void testLoginReturnsActiveUser() {
        User expected=user(true);
        when(users.findByEmail("sam@example.test")).thenReturn(Optional.of(expected));
        assertSame(expected,service.login(" sam@example.test ",PASSWORD));
    }

    @Test
    void testLoginRejectsNullPassword() {
        assertThrows(SecurityException.class,()->service.login("sam@example.test",null));
        verifyNoInteractions(users);
    }

    @Test
    void testLoginRejectsEmptyPassword() {
        assertThrows(SecurityException.class,()->service.login("sam@example.test",""));
        verifyNoInteractions(users);
    }

    @Test
    void testLoginRejectsOverlongPassword() {
        assertThrows(SecurityException.class,()->service.login("sam@example.test","x".repeat(73)));
        verifyNoInteractions(users);
    }

    @Test
    void testLoginHandlesNullEmail() {
        assertThrows(SecurityException.class,()->service.login(null,PASSWORD));
        verify(users).findByEmail("");
    }

    @Test
    void testLoginRejectsUnknownAccount() {
        assertThrows(SecurityException.class,()->service.login("unknown@example.test",PASSWORD));
    }

    @Test
    void testLoginRejectsWrongPassword() {
        when(users.findByEmail("sam@example.test")).thenReturn(Optional.of(user(true)));
        assertThrows(SecurityException.class,()->service.login("sam@example.test","wrong"));
    }

    @Test
    void testLoginRejectsInactiveAccount() {
        when(users.findByEmail("sam@example.test")).thenReturn(Optional.of(user(false)));
        var error=assertThrows(SecurityException.class,()->service.login("sam@example.test",PASSWORD));
        assertEquals("This account has been deactivated",error.getMessage());
    }

    @Test
    void testLoginTranslatesAmbiguousAccountFailure() {
        var failure=new IllegalStateException("Multiple matches");
        when(users.findByEmail("sam@example.test")).thenThrow(failure);
        var error=assertThrows(SecurityException.class,()->service.login("sam@example.test",PASSWORD));
        assertSame(failure,error.getCause());
        assertEquals("Multiple matches",error.getMessage());
    }

    @Test
    void testSignupNormalizesAndHashesCustomerDetails() {
        User saved=user(true);
        when(users.save(any())).thenReturn(saved);
        assertSame(saved,signup());
        ArgumentCaptor<User> account=ArgumentCaptor.forClass(User.class);
        verify(users).save(account.capture());
        Customer created=assertInstanceOf(Customer.class,account.getValue());
        assertEquals("sam@example.test",created.getEmail());
        assertEquals("Sam",created.getFullName());
        assertEquals("1234567",created.getPhoneNumber());
        assertEquals("Street",created.getDefaultDeliveryAddress());
        assertTrue(created.isActive());
        assertNull(created.getId());
        assertNull(created.getCreatedAt());
        assertTrue(BCrypt.checkpw(PASSWORD,created.getPasswordHash()));
    }

    @Test
    void testSignupRejectsDuplicateEmail() {
        when(users.findByEmail("sam@example.test")).thenReturn(Optional.of(user(true)));
        assertThrows(SecurityException.class,()->signup());
        verify(users,never()).save(any());
    }

    @Test
    void testSignupPreservesSaveFailure() {
        var failure=new IllegalStateException("Save failed");
        when(users.save(any())).thenThrow(failure);
        assertSame(failure,assertThrows(IllegalStateException.class,()->signup()));
    }

    @Test
    void testValidateEmailRejectsNull() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validateEmail(null));
    }

    @Test
    void testValidateEmailRejectsBlank() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validateEmail(" "));
    }

    @Test
    void testValidateEmailRejectsInvalid() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validateEmail("invalid"));
    }

    @Test
    void testValidateEmailPreservesPreviouslyAcceptedFormats() {
        assertEquals("sam+tag@sub.example.test", AuthService.validateEmail(" SAM+TAG@SUB.EXAMPLE.TEST "));
        assertEquals("a@b..", AuthService.validateEmail("a@b.."));
        assertEquals("a@.b.c", AuthService.validateEmail("a@.b.c"));
        assertEquals("a\u00A0b@c.d", AuthService.validateEmail("a\u00A0b@c.d"));
        assertEquals("a\001b@c.d", AuthService.validateEmail("a\001b@c.d"));
    }

    @Test
    void testValidateEmailRejectsMissingPartsExtraSeparatorsAndAsciiWhitespace() {
        String[] invalidEmails = {"@b.c", "a@b", "a@b.", "a@.c", "a@b.c@d",
                "a b@c.d", "a\tb@c.d", "a\nb@c.d", "a\013b@c.d", "a\fb@c.d", "a\rb@c.d"};
        for (String email : invalidEmails) {
            IllegalArgumentException error =
                    assertThrows(IllegalArgumentException.class, () -> AuthService.validateEmail(email));
            assertEquals("Enter a valid email address.", error.getMessage());
        }
    }

    @Test
    void testValidateEmailRejectsLong() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validateEmail("x".repeat(250)+"@a.test"));
    }

    @Test
    void testValidateRequiredTextRejectsNull() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validateRequiredText(null,"Name"));
    }

    @Test
    void testValidateRequiredTextRejectsBlank() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validateRequiredText(" ","Name"));
    }

    @Test
    void testValidateRequiredTextRejectsLong() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validateRequiredText("x".repeat(256),"Name"));
    }

    @Test
    void testValidatePasswordRejectsNull() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validatePassword(null));
    }

    @Test
    void testValidatePasswordRejectsBlank() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validatePassword(" "));
    }

    @Test
    void testValidatePasswordRejectsLongUtf8() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validatePassword("é".repeat(37)));
    }

    @Test
    void testValidatePhoneRejectsNull() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validatePhone(null));
    }

    @Test
    void testValidatePhoneRejectsShort() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validatePhone("123456"));
    }

    @Test
    void testValidatePhoneRejectsLongDigits() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validatePhone("1234567890123456"));
    }

    @Test
    void testValidatePhoneRejectsLetters() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validatePhone("123abc4567"));
    }

    @Test
    void testValidatePhoneRejectsLongFormatting() {
        assertThrows(IllegalArgumentException.class,()->AuthService.validatePhone("1"+"-".repeat(31)+"234567"));
    }

    @Test
    void testValidateEmailAccepts255Characters() {
        assertEquals(255,AuthService.validateEmail("x".repeat(248)+"@a.test").length());
    }

    @Test
    void testValidateRequiredTextTrimsAndAcceptsLimit() {
        assertEquals("x".repeat(255),AuthService.validateRequiredText(" "+"x".repeat(255)+" ","Name"));
    }

    @Test
    void testValidatePasswordAccepts72Utf8Bytes() {
        assertDoesNotThrow(()->AuthService.validatePassword("é".repeat(36)));
    }

    @Test
    void testValidatePhonePreservesFormatting() {
        assertEquals("+970 (123)-4567",AuthService.validatePhone(" +970 (123)-4567 "));
    }

}
