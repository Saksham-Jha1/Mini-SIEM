package com.byteshield.log_server;

import com.byteshield.log_server.model.LogEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LogControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private String url() {
        return "http://localhost:" + port + "/api/logs";
    }

    @Test
    void testPostLog_returnsOk() {
        LogEvent event = new LogEvent();
        event.setMachineId("PC-TEST");
        event.setEventType("FAILED_LOGIN");
        event.setMessage("Test failed login");

        ResponseEntity<LogEvent> response =
            restTemplate.postForEntity(url(), event, LogEvent.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("PC-TEST", response.getBody().getMachineId());
    }

    @Test
    void testGetAllLogs_returnsArray() {
        ResponseEntity<LogEvent[]> response =
            restTemplate.getForEntity(url(), LogEvent[].class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testGetHighAlerts_returnsArray() {
        ResponseEntity<LogEvent[]> response =
            restTemplate.getForEntity(url() + "/high", LogEvent[].class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }
}