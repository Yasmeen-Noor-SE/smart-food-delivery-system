package com.example.smartfooddeliverysystem.repository.connection;

import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import java.sql.*;
import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JdbcSupportTest {
    private static final Instant NOW=Instant.parse("2026-11-01T12:00:00Z");
    private DataSource source=mock(DataSource.class);
    private Connection connection=mock(Connection.class);
    @BeforeEach void setUp() throws Exception { when(source.getConnection()).thenReturn(connection); }

    @Test
    void testCommitsResultAndClosesConnection() throws Exception {
        assertEquals("saved",JdbcSupport.execute(source,"failed",c->{assertSame(connection,c);return "saved";}));
        verify(connection).setAutoCommit(false);
        verify(connection).commit();
        verify(connection).close();
    }

    @Test
    void testRollsBackSqlFailure() throws Exception {
        var failure=new SQLException("work");
        var error=assertThrows(RuntimeException.class,()->JdbcSupport.execute(source,"failed",c->{throw failure;}));
        assertTrue((Object)error==failure || error.getCause()==failure);
        verify(connection).rollback();
        verify(connection,never()).commit();
    }

    @Test
    void testRollsBackRuntimeFailure() throws Exception {
        var failure=new IllegalStateException("work");
        var error=assertThrows(RuntimeException.class,()->JdbcSupport.execute(source,"failed",c->{throw failure;}));
        assertTrue((Object)error==failure || error.getCause()==failure);
        verify(connection).rollback();
        verify(connection,never()).commit();
    }

    @Test
    void testPreservesRollbackFailureAsSuppressed() throws Exception {
        var failure=new IllegalStateException("work");
        SQLException rollback=new SQLException("rollback");
        doThrow(rollback).when(connection).rollback();
        assertSame(failure,assertThrows(IllegalStateException.class,()->JdbcSupport.execute(source,"failed",c->{throw failure;})));
        assertArrayEquals(new Throwable[]{rollback},failure.getSuppressed());
    }

    @Test
    void testWrapsConnectionFailure() throws Exception {
        SQLException failure=new SQLException("connection");
        when(source.getConnection()).thenThrow(failure);
        assertSame(failure,assertThrows(RuntimeException.class,()->JdbcSupport.execute(source,"failed",c->null)).getCause());
    }

    @Test
    void testReadsUtcInstantAndNull() throws Exception {
        ResultSet rows=mock(ResultSet.class);
        when(rows.getTimestamp(eq("time"),any(Calendar.class))).thenReturn(Timestamp.from(NOW),null);
        assertEquals(NOW,JdbcSupport.readInstant(rows,"time"));
        assertNull(JdbcSupport.readInstant(rows,"time"));
    }
}
