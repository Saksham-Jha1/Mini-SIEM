package com.byteshield.log_server;

import com.byteshield.log_server.model.LogEvent;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DetectionServiceTest {

    @Test
    void contextLoads() {
        assertTrue(true);
    }

    @Test
    void testLogEventFields() {
        LogEvent e = new LogEvent();
        e.setMachineId("PC-01");
        e.setEventType("FAILED_LOGIN");
        e.setMessage("Login failed");
        assertEquals("PC-01", e.getMachineId());
        assertEquals("FAILED_LOGIN", e.getEventType());
        assertEquals("Login failed", e.getMessage());
    }

    @Test
    void testLogEventSeverity() {
        LogEvent e = new LogEvent();
        e.setSeverity("HIGH");
        assertEquals("HIGH", e.getSeverity());
    }

    @Test
    void testLogEventNotNull() {
        assertNotNull(new LogEvent());
    }
}