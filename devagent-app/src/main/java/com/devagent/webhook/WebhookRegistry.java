package com.devagent.webhook;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Phase 2, single configured repository. Both keys are claimed atomically.
 * This registry deliberately fails closed when full; it is not durable job storage.
 */
@Component
public final class WebhookRegistry {

    private static final int MAX_ACCEPTED_ISSUES = 10_000;
    private final Set<UUID> deliveries = new HashSet<>();
    private final Set<Long> issues = new HashSet<>();

    public synchronized WebhookOutcome register(UUID delivery, long issueNumber) {
        if (deliveries.contains(delivery) || issues.contains(issueNumber)) {
            return WebhookOutcome.DUPLICATE;
        }
        if (issues.size() >= MAX_ACCEPTED_ISSUES) {
            return WebhookOutcome.CAPACITY_REACHED;
        }
        deliveries.add(delivery);
        issues.add(issueNumber);
        return WebhookOutcome.ACCEPTED;
    }
}
