package com.example.smartfooddeliverysystem.service;

import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.io.*;

class ApplicationTimeTest {
    private static final Instant NOW=Instant.parse("2026-11-01T12:00:00Z");

    @Test
    void testFixedClockUsesConfiguredZoneForDate() throws Exception {
        ApplicationTime value=new ApplicationTime(Clock.fixed(NOW,ZoneOffset.UTC),ZoneId.of("Pacific/Kiritimati"));
        assertEquals(NOW,value.now());
        assertEquals(ZoneId.of("Pacific/Kiritimati"),value.zone());
        assertEquals(LocalDate.of(2026,11,2),value.today());
    }

    @Test
    void testSystemInstanceIsReused() throws Exception {
        assertSame(ApplicationTime.system(),ApplicationTime.system());
    }

    @Test
    void testConfigurationRejectsMissingStream() {
        assertThrows(IllegalStateException.class,()->ApplicationTime.configured(null));
    }

    @Test
    void testConfigurationRejectsInvalidOrMissingZone() {
        for(String contents:List.of("app.time-zone=Invalid/Zone","other=value")) {
            var input=new ByteArrayInputStream(contents.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            assertThrows(RuntimeException.class,()->ApplicationTime.configured(input));
        }
    }

    @Test
    void testConfigurationWrapsReadFailureAndClosesStream() throws Exception {
        InputStream input=mock(InputStream.class);
        when(input.read(any(byte[].class),anyInt(),anyInt())).thenThrow(new IOException("read failed"));
        assertThrows(RuntimeException.class,()->ApplicationTime.configured(input));
        verify(input).close();
    }
}

