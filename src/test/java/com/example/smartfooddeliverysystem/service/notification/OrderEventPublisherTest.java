package com.example.smartfooddeliverysystem.service.notification;

import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.sql.*;
import com.example.smartfooddeliverysystem.model.notification.OrderEvent;

class OrderEventPublisherTest {

    @Test
    void testPublishesTransactionAndEventThenClearsState() throws Exception {
        Connection c=mock(Connection.class);
        OrderEvent event=OrderEvent.driverAssigned(1L);
        Observer listener=(subject,arg)->{OrderEventPublisher publisher=(OrderEventPublisher)subject;assertSame(c,publisher.getTransaction());assertSame(event,publisher.getEvent());};
        OrderEventPublisher publisher=new OrderEventPublisher(listener);
        publisher.publish(c,event);
        assertNull(publisher.getTransaction());
        assertNull(publisher.getEvent());
    }

    @Test
    void testNestedPublicationRestoresOuterState() throws Exception {
        Connection c=mock(Connection.class);
        OrderEvent outer=OrderEvent.driverAssigned(1L),inner=OrderEvent.driverAssigned(2L);
        OrderEventPublisher publisher=new OrderEventPublisher();
        publisher.addObserver((subject,arg)->{if(publisher.getEvent()==outer){try{publisher.publish(c,inner);}catch(SQLException e){throw new AssertionError(e);}assertSame(outer,publisher.getEvent());}});
        publisher.publish(c,outer);
        assertNull(publisher.getEvent());
    }

    @Test
    void testRestoresStateAfterSqlFailure() throws Exception {
        Throwable cause=new SQLException("notification");
        IllegalStateException failure=new IllegalStateException("listener failed",cause);
        OrderEventPublisher publisher=new OrderEventPublisher((subject,arg)->{throw failure;});
        var error=assertThrows(SQLException.class,()->publisher.publish(mock(Connection.class),OrderEvent.driverAssigned(1L)));
        assertSame(cause,error);
        assertNull(publisher.getEvent());
        assertNull(publisher.getTransaction());
    }

    @Test
    void testRestoresStateAfterRuntimeFailure() throws Exception {
        Throwable cause=new IllegalArgumentException("listener");
        IllegalStateException failure=new IllegalStateException("listener failed",cause);
        OrderEventPublisher publisher=new OrderEventPublisher((subject,arg)->{throw failure;});
        var error=assertThrows(IllegalStateException.class,()->publisher.publish(mock(Connection.class),OrderEvent.driverAssigned(1L)));
        assertSame(failure,error);
        assertNull(publisher.getEvent());
        assertNull(publisher.getTransaction());
    }

    @Test
    void testRejectsNullTransactionAndEvent() throws Exception {
        OrderEventPublisher publisher=new OrderEventPublisher();
        assertThrows(NullPointerException.class,()->publisher.publish(null,OrderEvent.driverAssigned(1L)));
        assertThrows(NullPointerException.class,()->publisher.publish(mock(Connection.class),null));
    }
}

