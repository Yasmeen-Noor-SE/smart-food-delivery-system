package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.menu.MenuItem;
import org.junit.jupiter.api.*;
import java.sql.*;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.*;
import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MenuItemRepositoryTest {
    private static final Instant CREATED=Instant.parse("2026-11-04T07:02:34Z");
    private DataSource source;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet rows;
    private MenuItemRepository repository;

    @BeforeEach
    void setUp() throws SQLException {
        source=mock(DataSource.class);
        connection=mock(Connection.class);
        statement=mock(PreparedStatement.class);
        rows=mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(statement.executeUpdate()).thenReturn(1);
        repository=new MenuItemRepository(source);
    }

    private MenuItem item() {
        return new MenuItem(10L,1L,"Kufta","Kufta with Vegetables",new BigDecimal("12.50"),"photo",true,true,CREATED);
    }

    private void arrangeRow() throws SQLException {
        when(rows.next()).thenReturn(true,false);
        when(rows.getLong("id")).thenReturn(10L);
        when(rows.getLong("restaurant_id")).thenReturn(1L);
        when(rows.getString("name")).thenReturn("Kufta");
        when(rows.getString("description")).thenReturn("Kufta with Vegetables");
        when(rows.getBigDecimal("price")).thenReturn(new BigDecimal("12.50"));
        when(rows.getString("image_url")).thenReturn("photo");
        when(rows.getBoolean("is_available")).thenReturn(true);
        when(rows.getBoolean("is_active")).thenReturn(true);
        when(rows.getTimestamp(eq("created_at"),any(Calendar.class))).thenReturn(Timestamp.from(CREATED));
    }

    private void assertMapped(MenuItem result) {
        assertAll(
                ()->assertEquals(10L,result.getId()),
                ()->assertEquals(1L,result.getRestaurantId()),
                ()->assertEquals("Kufta",result.getName()),
                ()->assertEquals("Kufta with Vegetables",result.getDescription()),
                ()->assertEquals(new BigDecimal("12.50"),result.getPrice()),
                ()->assertEquals("photo",result.getImageUrl()),
                ()->assertTrue(result.isAvailable()),
                ()->assertTrue(result.isActive()),
                ()->assertEquals(CREATED,result.getCreatedAt()));
    }

    @Test
    void testFindByIdMapsFieldsAndBindsId() throws Exception {
        arrangeRow();

        var result=repository.findById(10L);

        assertMapped(result.orElseThrow());
        verify(connection).prepareStatement("SELECT * FROM menu_items WHERE id = ?");
        verify(statement).setLong(1,10L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByIdReturnsEmpty() throws Exception {
        assertTrue(repository.findById(10L).isEmpty());
    }

    @Test
    void testFindByIdPreservesQueryFailure() throws Exception {
        SQLException failure=new SQLException("Read failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findById(10L));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByRestaurantIdMapsFieldsAndBindsId() throws Exception {
        arrangeRow();

        var result=repository.findByRestaurantId(1L);

        assertMapped(result.get(0));
        verify(connection).prepareStatement("SELECT * FROM menu_items WHERE restaurant_id = ? AND is_active = true ORDER BY created_at");
        verify(statement).setLong(1,1L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByRestaurantIdReturnsEmpty() throws Exception {
        assertTrue(repository.findByRestaurantId(1L).isEmpty());
    }

    @Test
    void testFindAvailableByRestaurantIdMapsFieldsAndBindsId() throws Exception {
        arrangeRow();

        var result=repository.findAvailableByRestaurantId(1L);

        assertMapped(result.get(0));
        verify(connection).prepareStatement("SELECT * FROM menu_items WHERE restaurant_id = ? AND is_active = true AND is_available = true ORDER BY created_at");
        verify(statement).setLong(1,1L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindAvailableByRestaurantIdReturnsEmpty() throws Exception {
        assertTrue(repository.findAvailableByRestaurantId(1L).isEmpty());
    }

    @Test
    void testFindAvailableByRestaurantIdPreservesQueryFailure() throws Exception {
        SQLException failure=new SQLException("Read failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findAvailableByRestaurantId(1L));
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSaveBindsFieldsAndReturnsGeneratedIdentity() throws Exception {
        arrangeRow();
        MenuItem original=new MenuItem(null,1L,"Kufta","Kufta with Vegetables",new BigDecimal("12.50"),"photo",true,true,null);

        MenuItem saved=repository.save(original);

        assertMapped(saved);
        assertNull(original.getId());
        verify(statement).setLong(1,1L);
        verify(statement).setString(2,"Kufta");
        verify(statement).setString(3,"Kufta with Vegetables");
        verify(statement).setBigDecimal(4,new BigDecimal("12.50"));
        verify(statement).setString(5,"photo");
        verify(statement).setBoolean(6,true);
        verify(statement).setBoolean(7,true);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSaveRejectsMissingGeneratedId() throws Exception {
        var error=assertThrows(RuntimeException.class,()->repository.save(item()));
        assertEquals("Insert failed, no ID returned",error.getMessage());
        verify(rows).close();
    }

    @Test
    void testImageReferenceCheckReturnsReferenced() throws Exception {
        when(rows.next()).thenReturn(true);
        when(rows.getBoolean(1)).thenReturn(true);
        assertEquals(true,repository.isImageInUse("photo"));
        verify(statement).setString(1,"photo");
    }

    @Test
    void testImageReferenceCheckReturnsUnreferenced() throws Exception {
        when(rows.next()).thenReturn(true);
        when(rows.getBoolean(1)).thenReturn(false);
        assertEquals(false,repository.isImageInUse("photo"));
        verify(statement).setString(1,"photo");
    }

    @Test
    void testImageReferenceCheckRejectsMissingResult() throws Exception {
        var error=assertThrows(RuntimeException.class,()->repository.isImageInUse("photo"));
        assertEquals("Photo reference check returned no result",error.getCause().getMessage());
    }

    @Test
    void testUpdateBindsEditableFields() throws Exception {
        repository.update(item());
        verify(statement).setString(1,"Kufta");
        verify(statement).setString(2,"Kufta with Vegetables");
        verify(statement).setBigDecimal(3,new BigDecimal("12.50"));
        verify(statement).setString(4,"photo");
        verify(statement).setBoolean(5,true);
        verify(statement).setLong(6,10L);
    }

    @Test
    void testSetAvailableBindsAvailable() throws Exception {
        repository.setAvailable(10L,true);
        verify(statement).setBoolean(1,true);
        verify(statement).setLong(2,10L);
    }

    @Test
    void testSoftDeleteBindsItemId() throws Exception {
        repository.softDelete(10L);
        verify(statement).setLong(1,10L);
        verify(connection).prepareStatement("UPDATE menu_items SET is_active = false WHERE id = ? AND is_active = true");
    }

    @Test
    void testUpdateRejectsConcurrentChange() throws Exception {
        when(statement.executeUpdate()).thenReturn(0);
        assertThrows(IllegalArgumentException.class,()->repository.update(item()));
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testUpdatePreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Write failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.update(item()));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testSetAvailableRejectsConcurrentChange() throws Exception {
        when(statement.executeUpdate()).thenReturn(0);
        assertThrows(IllegalArgumentException.class,()->repository.setAvailable(10L,true));
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSetAvailablePreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Write failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.setAvailable(10L,true));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testSoftDeleteRejectsConcurrentChange() throws Exception {
        when(statement.executeUpdate()).thenReturn(0);
        assertThrows(IllegalArgumentException.class,()->repository.softDelete(10L));
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSoftDeletePreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Write failed");
        when(statement.executeUpdate()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.softDelete(10L));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

    @Test
    void testSavePreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Query failed");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.save(item()));
        assertSame(failure,error.getCause());
        verify(connection).close();
    }

}
