package com.devagent.webhook;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class WebhookRegistryTest {
    @Test
    void onlyOneConcurrentClaimForIssue() throws Exception {
        var registry = new WebhookRegistry();
        try (var executor = Executors.newFixedThreadPool(8)) {
            var tasks = IntStream.range(0, 40)
                    .<Callable<WebhookOutcome>>mapToObj(i -> () -> registry.register(UUID.randomUUID(), 1))
                    .toList();
            int accepted = 0;
            for (var future : executor.invokeAll(tasks)) {
                if (future.get() == WebhookOutcome.ACCEPTED) accepted++;
            }
            assertEquals(1, accepted);
        }
    }

    @Test
    void preventsDeliveryReuseAndLimitsMemory() {
        var registry = new WebhookRegistry();
        UUID first = UUID.randomUUID();
        assertEquals(WebhookOutcome.ACCEPTED, registry.register(first, 1));
        assertEquals(WebhookOutcome.DUPLICATE, registry.register(first, 2));
        assertEquals(WebhookOutcome.DUPLICATE, registry.register(UUID.randomUUID(), 1));
        for (int i = 2; i <= 10_000; i++) {
            assertEquals(WebhookOutcome.ACCEPTED, registry.register(UUID.randomUUID(), i));
        }
        assertEquals(WebhookOutcome.CAPACITY_REACHED, registry.register(UUID.randomUUID(), 10_001));
        assertEquals(WebhookOutcome.DUPLICATE, registry.register(first, 1));
    }
}
