package com.example.smartfooddeliverysystem.model.delivery;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AssignmentStrategyTypeTest {

    @Test
    void testCreatesCorrespondingStrategies() {
        assertInstanceOf(NearestDriverStrategy.class,AssignmentStrategyType.NEAREST.createStrategy());
        assertInstanceOf(FastestDriverStrategy.class,AssignmentStrategyType.FASTEST.createStrategy());
        assertEquals("Nearest Driver",AssignmentStrategyType.NEAREST.getDisplayName());
        assertEquals("Fastest Driver",AssignmentStrategyType.FASTEST.getDisplayName());
    }
}

