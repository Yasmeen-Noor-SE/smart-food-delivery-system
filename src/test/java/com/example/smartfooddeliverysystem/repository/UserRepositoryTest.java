package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.user.*;
import org.junit.jupiter.api.*;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserRepositoryTest {
    private static final Instant CREATED=Instant.parse("2026-11-01T12:00:00Z");
    private DataSource source;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet rows;
    private UserRepository repository;
    @BeforeEach
    void setUp() throws SQLException {
        source=mock(DataSource.class);
        connection=mock(Connection.class);
        statement=mock(PreparedStatement.class);
        rows=mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        repository=new UserRepository(source);
    }
    private void arrangeRow(String role) throws SQLException {
        when(rows.next()).thenReturn(true,false);
        when(rows.getLong("id")).thenReturn(7L);
        when(rows.getString("email")).thenReturn("soso@example.test");
        when(rows.getString("password_hash")).thenReturn("hash");
        when(rows.getString("full_name")).thenReturn("Sameera");
        when(rows.getString("phone_number")).thenReturn("1234567");
        when(rows.getString("role")).thenReturn(role);
        when(rows.getBoolean("is_active")).thenReturn(true);
        when(rows.getTimestamp(eq("created_at"),any(Calendar.class))).thenReturn(Timestamp.from(CREATED));
    }
    private void assertFields(User result,User.Role role) {
        assertAll(
                ()->assertEquals(7L,result.getId()),
                ()->assertEquals("soso@example.test",result.getEmail()),
                ()->assertEquals("hash",result.getPasswordHash()),
                ()->assertEquals("Sameera",result.getFullName()),
                ()->assertEquals("1234567",result.getPhoneNumber()),
                ()->assertEquals(role,result.getRole()),
                ()->assertTrue(result.isActive()),
                ()->assertEquals(CREATED,result.getCreatedAt()));
    }

    private void verifyAccountDetails() throws SQLException {
        verify(statement).setString(1,"soso@example.test");
        verify(statement).setString(2,"hash");
        verify(statement).setString(3,"Sameera");
        verify(statement).setString(4,"1234567");
    }

    @Test
    void testFindByIdMapsAdmin() throws Exception {
        arrangeRow("ADMIN");
        User result=repository.findById(7L).orElseThrow();
        assertInstanceOf(Admin.class,result);
        assertFields(result,User.Role.ADMIN);
        verify(statement).setLong(1,7L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSaveRebuildsAdminWithGeneratedFields() throws Exception {
        arrangeRow("ADMIN");
        User original=new Admin(null,"soso@example.test","hash","Sameera","1234567",true,null);

        User saved=repository.save(original);

        assertInstanceOf(Admin.class,saved);
        assertFields(saved,User.Role.ADMIN);
        assertNull(original.getId());

        verifyAccountDetails();
        verify(statement).setString(5,"ADMIN");
        verify(statement).setBoolean(6,true);
    }

    @Test
    void testFindByIdMapsCustomer() throws Exception {
        arrangeRow("CUSTOMER");
        User result=repository.findById(7L).orElseThrow();
        assertInstanceOf(Customer.class,result);
        assertFields(result,User.Role.CUSTOMER);
        verify(statement).setLong(1,7L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSaveRebuildsCustomerWithGeneratedFields() throws Exception {
        arrangeRow("CUSTOMER");
        User original=new Customer(null,"soso@example.test","hash","Sameera","1234567",true,null,"Main Street");

        User saved=repository.save(original);

        assertInstanceOf(Customer.class,saved);
        assertFields(saved,User.Role.CUSTOMER);
        assertNull(original.getId());
        assertEquals("Main Street",((Customer)saved).getDefaultDeliveryAddress());
        verifyAccountDetails();
        verify(statement).setString(5,"CUSTOMER");
        verify(statement).setBoolean(6,true);
    }

    @Test
    void testFindByIdMapsManager() throws Exception {
        arrangeRow("MANAGER");
        User result=repository.findById(7L).orElseThrow();
        assertInstanceOf(Manager.class,result);
        assertFields(result,User.Role.MANAGER);
        verify(statement).setLong(1,7L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSaveRebuildsManagerWithGeneratedFields() throws Exception {
        arrangeRow("MANAGER");
        User original=new Manager(null,"soso@example.test","hash","Sameera","1234567",true,null,12L);

        User saved=repository.save(original);

        assertInstanceOf(Manager.class,saved);
        assertFields(saved,User.Role.MANAGER);
        assertNull(original.getId());
        assertEquals(12L,((Manager)saved).getRestaurantId());
        verifyAccountDetails();
        verify(statement).setString(5,"MANAGER");
        verify(statement).setBoolean(6,true);
    }

    @Test
    void testFindByEmailBindsBothEmailParameters() throws Exception {
        arrangeRow("CUSTOMER");
        assertFields(repository.findByEmail("soso@example.test").orElseThrow(),User.Role.CUSTOMER);
        verify(statement).setString(1,"soso@example.test");
        verify(statement).setString(2,"soso@example.test");
    }

    @Test
    void testFindByEmailAcceptsSingleCaseInsensitiveMatch() throws Exception {
        arrangeRow("CUSTOMER");
        assertEquals("soso@example.test",repository.findByEmail("SOSO@example.test").orElseThrow().getEmail());
    }

    @Test
    void testFindByEmailPrefersExactSpellingWhenMultipleAccountsMatch() throws Exception {
        arrangeRow("CUSTOMER");
        when(rows.next()).thenReturn(true,true);
        assertEquals("soso@example.test",repository.findByEmail("soso@example.test").orElseThrow().getEmail());
    }

    @Test
    void testFindByEmailRejectsAmbiguousNonExactMatch() throws Exception {
        arrangeRow("CUSTOMER");
        when(rows.next()).thenReturn(true,true);
        var error=assertThrows(IllegalStateException.class,()->repository.findByEmail("SOSO@example.test"));
        assertEquals("Multiple accounts match this email. Use its exact spelling or contact an administrator.",error.getMessage());
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByIdReturnsEmpty() throws Exception {
        assertTrue(repository.findById(7L).isEmpty());
    }

    @Test
    void testFindByIdPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Query failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findById(7L));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testFindByEmailReturnsEmpty() throws Exception {
        assertTrue(repository.findByEmail("soso@example.test").isEmpty());
    }

    @Test
    void testFindByEmailPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Query failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findByEmail("soso@example.test"));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testSaveRejectsMissingGeneratedId() throws Exception {
        User user=new Admin(null,"soso@example.test","hash","Sameera","1234567",true,null);
        var error=assertThrows(RuntimeException.class,()->repository.save(user));
        assertEquals("Insert failed, no ID returned",error.getMessage());
    }

    @Test
    void testSavePreservesDatabaseFailure() throws Exception {
        SQLException failure=new SQLException("Insert failed",(String)null);
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.save(new Admin(null,"soso@example.test","hash","Sameera","1234567",true,null)));
        assertEquals("Failed to save user",error.getMessage());
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testFindByIdMapsInactiveAndNullableDate() throws Exception {
        arrangeRow("MANAGER");
        when(rows.getBoolean("is_active")).thenReturn(false);
        when(rows.getTimestamp(eq("created_at"),any(Calendar.class))).thenReturn(null);
        User result=repository.findById(7L).orElseThrow();
        assertFalse(result.isActive());
        assertNull(result.getCreatedAt());
    }

}


