package com.example.smartfooddeliverysystem.repository.connection;

import org.junit.jupiter.api.*;
import java.util.*;
import java.io.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DatabaseConnectionManagerTest {
    private Object previous;
    private java.lang.reflect.Field instance;
    @BeforeEach void isolateSingleton() throws Exception { instance=DatabaseConnectionManager.class.getDeclaredField("instance");instance.setAccessible(true);previous=instance.get(null);instance.set(null,null); }
    @AfterEach void restoreSingleton() throws Exception { instance.set(null,previous); }

    @Test
    void testCreatesSingletonAndReusesMockedPool() throws Exception {
        assertSame(DatabaseConnectionManager.getInstance(),DatabaseConnectionManager.getInstance());
        try(var pools=mockConstruction(com.zaxxer.hikari.HikariDataSource.class)) {
            var manager=DatabaseConnectionManager.getInstance();
            var pool=manager.getDataSource();
            assertSame(pool,manager.getDataSource());
            assertEquals(1,pools.constructed().size());
        }
    }

    @Test
    void testWrapsConfigurationReadFailure() throws Exception {
        try(var properties=mockConstruction(Properties.class,(value,context)->doThrow(new IOException("read failed")).when(value).load(any(InputStream.class)))) {
            var error=assertThrows(RuntimeException.class,()->DatabaseConnectionManager.getInstance().getDataSource());
            assertInstanceOf(IOException.class,error.getCause());
        }
    }

    @Test
    void testMissingConfigurationReportsSetupInstructions() {
        var error=assertThrows(RuntimeException.class,()->DatabaseConnectionManager.loadProperties(null));
        assertTrue(error.getMessage().contains("application.properties not found"));
    }

    @Test
    void testConfigurationStreamIsLoadedAndClosed() throws Exception {
        InputStream input=spy(new ByteArrayInputStream("db.url=jdbc:example\ndb.username=test".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        Properties values=DatabaseConnectionManager.loadProperties(input);
        assertEquals("jdbc:example",values.getProperty("db.url"));
        assertEquals("test",values.getProperty("db.username"));
        verify(input).close();
    }
}
