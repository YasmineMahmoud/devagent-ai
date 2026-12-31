package com.devagent.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
class HealthEndpointTest {

    @Autowired
    private TestRestTemplate client;

    @Test
    void getHealthReturnsJson() {
        var response = client.getForEntity("/health", String.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getHeaders().getContentType());
        assertTrue(MediaType.APPLICATION_JSON.isCompatibleWith(response.getHeaders().getContentType()));
        assertEquals("{\"status\":\"UP\"}", response.getBody());
    }

    @Test
    void unknownEndpointReturnsNotFound() {
        assertEquals(HttpStatus.NOT_FOUND,
                client.getForEntity("/not-found", String.class).getStatusCode());
    }

    @Test
    void postHealthIsNotAllowed() {
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED,
                client.postForEntity("/health", null, String.class).getStatusCode());
    }
}
