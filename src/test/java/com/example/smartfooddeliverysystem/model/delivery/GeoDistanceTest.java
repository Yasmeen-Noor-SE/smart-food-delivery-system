package com.example.smartfooddeliverysystem.model.delivery;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class GeoDistanceTest {

    @Test
    void testKnownEquatorialDistance() throws Exception {
        assertEquals(111.195,GeoDistance.kilometers(0,0,0,1),0.001);
    }

    @Test
    void testIdenticalCoordinatesHaveZeroDistance() throws Exception {
        assertEquals(0,GeoDistance.kilometers(31,35,31,35));
    }

    @Test
    void testAntipodalAndBoundaryCoordinatesAreFinite() throws Exception {
        assertEquals(Math.PI*6371,GeoDistance.kilometers(-90,-180,90,180),0.001);
    }

    @Test
    void testDistanceIsSymmetric() throws Exception {
        assertEquals(GeoDistance.kilometers(31,35,32,36),GeoDistance.kilometers(32,36,31,35),0.000001);
    }

    @Test
    void testRejectsNanLatitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->GeoDistance.kilometers(Double.NaN,0,0,0));
    }

    @Test
    void testRejectsHighLatitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->GeoDistance.kilometers(90.01,0,0,0));
    }

    @Test
    void testRejectsNanLongitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->GeoDistance.kilometers(0,Double.NaN,0,0));
    }

    @Test
    void testRejectsHighLongitude() throws Exception {
        assertThrows(IllegalArgumentException.class,()->GeoDistance.kilometers(0,180.01,0,0));
    }

    @Test
    void testRejectsInvalidDestination() throws Exception {
        assertThrows(IllegalArgumentException.class,()->GeoDistance.kilometers(0,0,-91,0));
    }
}
