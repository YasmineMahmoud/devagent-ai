package com.devagent.api;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.Map;

class HealthControllerTest {

    @Test
    void healthReportsUp() {
        assertEquals(Map.of("status", "UP"), new HealthController().health());
    }
}
