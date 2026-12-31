package com.devagent.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public final class WebhookSettings {

    private final String secret;
    private final String owner;
    private final String repository;

    public WebhookSettings(
            @Value("${devagent.github.webhook-secret:}") String secret,
            @Value("${devagent.github.repository-owner:}") String owner,
            @Value("${devagent.github.repository-name:}") String repository) {
        this.secret = secret;
        this.owner = owner;
        this.repository = repository;
    }

    public boolean isConfigured() {
        return !secret.isBlank()
                && owner.matches("[A-Za-z0-9-]{1,39}")
                && repository.matches("[A-Za-z0-9_.-]{1,100}")
                && !repository.equals(".") && !repository.equals("..");
    }

    public String secret() {
        return secret;
    }

    public String fullName() {
        return owner + "/" + repository;
    }
}
