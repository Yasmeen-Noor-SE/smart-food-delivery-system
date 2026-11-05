package com.example.smartfooddeliverysystem.repository;

import com.example.smartfooddeliverysystem.model.promotion.Promotion;
import org.junit.jupiter.api.*;
import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PromotionRepositoryTest {
    private static final LocalDate EXPIRY=LocalDate.of(2026,12,31);
    private DataSource source;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet rows;
    private PromotionRepository repository;
    @BeforeEach
    void setUp() throws SQLException {
        source=mock(DataSource.class);
        connection=mock(Connection.class);
        statement=mock(PreparedStatement.class);
        rows=mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        repository=new PromotionRepository(source);
    }
    private Promotion promotion(Long id,BigDecimal cap) { return new Promotion(id,1L,"SAVE10",BigDecimal.TEN,new BigDecimal("20"),cap,EXPIRY,true,4); }
    private void arrangeRow(BigDecimal cap) throws SQLException {
        when(rows.next()).thenReturn(true,false);
        when(rows.getLong("id")).thenReturn(8L);
        when(rows.getLong("restaurant_id")).thenReturn(1L);
        when(rows.getString("code")).thenReturn("SAVE10");
        when(rows.getBigDecimal("percentage")).thenReturn(BigDecimal.TEN);
        when(rows.getBigDecimal("minimum_subtotal")).thenReturn(new BigDecimal("20"));
        when(rows.getBigDecimal("maximum_discount")).thenReturn(cap);
        when(rows.getObject("expires_on",LocalDate.class)).thenReturn(EXPIRY);
        when(rows.getBoolean("active")).thenReturn(true);
        when(rows.getLong("version")).thenReturn(4L);
    }

    @Test
    void testFindByRestaurantMapsRowsAndBindsRestaurant() throws Exception {
        arrangeRow(new BigDecimal("5"));
        assertEquals(List.of(promotion(8L,new BigDecimal("5"))),repository.findByRestaurant(1L));
        verify(statement).setLong(1,1L);
        verify(connection).prepareStatement("SELECT * FROM promotions WHERE restaurant_id=? ORDER BY id DESC");
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByRestaurantReturnsEmpty() throws Exception {
        assertTrue(repository.findByRestaurant(1L).isEmpty());
    }

    @Test
    void testFindByCodeNormalizesAndMapsPromotion() throws Exception {
        arrangeRow(null);
        assertEquals(Optional.of(promotion(8L,null)),repository.findByCode(" save10 "));
        verify(statement).setString(1,"SAVE10");
    }

    @Test
    void testFindByCodeReturnsEmpty() throws Exception {
        assertTrue(repository.findByCode("unknown").isEmpty());
    }

    @Test
    void testSaveInsertBindsFieldsOwnershipAndVersion() throws Exception {
        arrangeRow(null);
        Promotion value=promotion(null,null);
        assertEquals(promotion(8L,null),repository.save(value,7L));
        verify(connection).prepareStatement(startsWith("INSERT INTO promotions"));
        verify(statement).setLong(1,1L);
        verify(statement).setString(2,"SAVE10");
        verify(statement).setBigDecimal(3,new BigDecimal("10.00"));
        verify(statement).setBigDecimal(4,new BigDecimal("20.00"));
        verify(statement).setNull(5,Types.NUMERIC);
        verify(statement).setObject(6,EXPIRY);
        verify(statement).setBoolean(7,true);
        verify(statement).setLong(8,1L);
        verify(statement).setLong(9,7L);
        verify(statement,never()).setLong(eq(10),anyLong());
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSaveInsertRejectsOwnershipOrVersionConflict() throws Exception {
        var error=assertThrows(IllegalStateException.class,()->repository.save(promotion(null,null),7L));
        assertEquals("Promotion or restaurant ownership changed. Refresh and retry.",error.getMessage());
    }

    @Test
    void testSaveUpdateBindsFieldsOwnershipAndVersion() throws Exception {
        arrangeRow(new BigDecimal("5"));
        Promotion value=promotion(8L,new BigDecimal("5"));
        assertEquals(promotion(8L,new BigDecimal("5")),repository.save(value,7L));
        verify(connection).prepareStatement(startsWith("UPDATE promotions"));
        verify(statement).setLong(1,1L);
        verify(statement).setString(2,"SAVE10");
        verify(statement).setBigDecimal(3,new BigDecimal("10.00"));
        verify(statement).setBigDecimal(4,new BigDecimal("20.00"));
        verify(statement).setBigDecimal(5,new BigDecimal("5.00"));
        verify(statement).setObject(6,EXPIRY);
        verify(statement).setBoolean(7,true);
        verify(statement).setLong(8,1L);
        verify(statement).setLong(9,7L);
        verify(statement).setLong(10,8L);
        verify(statement).setLong(11,4L);
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSaveUpdateRejectsOwnershipOrVersionConflict() throws Exception {
        var error=assertThrows(IllegalStateException.class,()->repository.save(promotion(8L,new BigDecimal("5")),7L));
        assertEquals("Promotion or restaurant ownership changed. Refresh and retry.",error.getMessage());
    }

    @Test
    void testFindByRestaurantPreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database unavailable");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findByRestaurant(1L));
        assertEquals("Unable to access promotions. Check migration 006.",error.getMessage());
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testFindByCodePreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database unavailable");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.findByCode("SAVE10"));
        assertEquals("Unable to access promotions. Check migration 006.",error.getMessage());
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSavePreservesSqlFailure() throws Exception {
        SQLException failure=new SQLException("Database unavailable");
        when(statement.executeQuery()).thenThrow(failure);
        var error=assertThrows(RuntimeException.class,()->repository.save(promotion(null,null),7L));
        assertEquals("Unable to access promotions. Check migration 006.",error.getMessage());
        assertSame(failure,error.getCause());
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void testSaveTranslatesDuplicateCode() throws Exception {
        when(statement.executeQuery()).thenThrow(new SQLException("Duplicate","23505"));
        var error=assertThrows(IllegalArgumentException.class,()->repository.save(promotion(null,null),7L));
        assertEquals("That promo code already exists. Choose another.",error.getMessage());
    }

}
