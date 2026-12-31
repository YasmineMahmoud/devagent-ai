package com.devagent.webhook;

public enum WebhookOutcome {
    ACCEPTED,
    DUPLICATE,
    IGNORED,
    INVALID_SIGNATURE,
    INVALID_EVENT,
    REPOSITORY_NOT_ALLOWED,
    NOT_CONFIGURED,
    CAPACITY_REACHED
}
