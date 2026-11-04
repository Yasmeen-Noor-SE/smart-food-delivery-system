package com.example.smartfooddeliverysystem.model.order;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FulfillmentSettingsTest {

    @Test
    void testRejectsZeroPreparation() {
        assertThrows(IllegalArgumentException.class,()->new FulfillmentSettings(0,120,0));
    }

    @Test
    void testRejectsExcessPreparation() {
        assertThrows(IllegalArgumentException.class,()->new FulfillmentSettings(1441,2000,0));
    }

    @Test
    void testRejectsEqualConfirmation() {
        assertThrows(IllegalArgumentException.class,()->new FulfillmentSettings(30,30,0));
    }

    @Test
    void testRejectsExcessConfirmation() {
        assertThrows(IllegalArgumentException.class,()->new FulfillmentSettings(30,10081,0));
    }

    @Test
    void testRejectsNegativeVersion() {
        assertThrows(IllegalArgumentException.class,()->new FulfillmentSettings(30,120,-1));
    }

    @Test
    void testDerivesConfirmationLead() {
        assertEquals(120,new FulfillmentSettings(30,0).confirmationLeadMinutes());
        assertEquals(230,new FulfillmentSettings(200,0).confirmationLeadMinutes());
    }

    @Test
    void testAcceptsBounds() {
        assertDoesNotThrow(()->new FulfillmentSettings(1,2,0));
        assertDoesNotThrow(()->new FulfillmentSettings(1440,10080,0));
    }
}
