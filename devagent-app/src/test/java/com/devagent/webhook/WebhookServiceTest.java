package com.devagent.webhook;

import com.devagent.config.WebhookSettings;
import com.devagent.security.WebhookSignatureValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WebhookServiceTest {

    @Test
    void unconfiguredWebhookFailsClosed() {
        var service = new WebhookService(new WebhookSettings("", "", ""),
                new WebhookSignatureValidator(), new WebhookRegistry(), new ObjectMapper());
        assertEquals(WebhookOutcome.NOT_CONFIGURED,
                service.receive("issues", "invalid", null, new byte[0]));
    }
}
